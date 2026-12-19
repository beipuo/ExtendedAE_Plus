package com.extendedae_plus.wireless;

import ae2.api.networking.GridFlags;
import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridConnection;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IGridService;
import ae2.api.networking.IGridServiceProvider;
import ae2.api.networking.IManagedGridNode;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.PlusConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.World;

/**
 * Grid callbacks only update membership. Physical links are reconciled after the
 * AE tick, since creating a connection can merge grids and re-enter addNode.
 */
@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID)
public final class WirelessService implements IGridService, IGridServiceProvider {
    private static final Map<IGridNode, WirelessService> ENDPOINTS = new LinkedHashMap<>();
    private static final Map<IGridNode, IGridConnection> LINKS = new IdentityHashMap<>();
    private static final Map<Long, IManagedGridNode> HUBS = new HashMap<>();
    private static final Map<Long, Integer> ONLINE = new HashMap<>();
    private static final Map<Channel, IGridNode> MASTERS = new HashMap<>();
    private static int countdown;

    @Override
    public void addNode(IGridNode node, NBTTagCompound data) {
        if (node.getOwner() instanceof RadioTile) {
            ENDPOINTS.put(node, this);
            requestRefresh();
        }
    }

    @Override
    public void removeNode(IGridNode node) {
        if (ENDPOINTS.remove(node, this)) {
            requestRefresh();
        }
    }

    public static void clear() {
        ENDPOINTS.clear();
        LINKS.clear();
        HUBS.clear();
        ONLINE.clear();
        MASTERS.clear();
        countdown = 0;
    }

    static void requestRefresh() {
        countdown = 0;
    }

    static RadioTile findRadio(World world, UUID id) {
        for (var node : ENDPOINTS.keySet()) {
            if (node.getOwner() instanceof RadioTile radio && radio.id().equals(id)
                    && radio.getWorld() == world && radio.getGridNode() != null) return radio;
        }
        return null;
    }

    static int online(long channel) {
        return ONLINE.getOrDefault(channel, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || --countdown > 0) {
            return;
        }
        countdown = 10;
        if (ENDPOINTS.isEmpty() && LINKS.isEmpty() && HUBS.isEmpty()) {
            return;
        }

        var nodes = new ArrayList<>(ENDPOINTS.keySet());
        var requests = new IdentityHashMap<IGridNode, IGridNode>();
        var channels = new IdentityHashMap<IGridNode, Channel>();
        var activeMasters = new HashMap<Channel, IGridNode>();
        Set<Long> activeHubs = new HashSet<>();
        ONLINE.clear();

        for (var node : nodes) {
            if (node.getOwner() instanceof RadioTile tile && tile.isLabeled()) {
                if (tile.label().isEmpty()) {
                    continue;
                }
                long id = Labels.get(tile.getWorld()).resolve(tile.namespace(), tile.label());
                if (id == 0 || id != tile.frequency()) {
                    tile.setLabel("", 0);
                    continue;
                }
                activeHubs.add(id);
                var hub = HUBS.computeIfAbsent(id, key -> createHub(node.getLevel().getMinecraftServer().getWorld(0)));
                requests.put(node, hub.getNode());
                ONLINE.merge(id, 1, Integer::sum);
                continue;
            }
            Channel channel = channel(node);
            if (channel == null) {
                continue;
            }
            if (node.getOwner() instanceof RadioTile radio && radio.master()) {
                // Preserve the first live master when unrelated devices join the grid.
                if (MASTERS.get(channel) == node) {
                    activeMasters.put(channel, node);
                } else {
                    activeMasters.putIfAbsent(channel, node);
                }
            } else {
                channels.put(node, channel);
            }
        }
        MASTERS.clear();
        MASTERS.putAll(activeMasters);
        channels.forEach((node, key) -> {
            var master = MASTERS.get(key);
            if (master != null && inRange(node, master)) {
                requests.put(node, master);
            }
        });

        // Remove every stale link before joining the next channel.
        var stale = new ArrayList<IGridConnection>();
        LINKS.entrySet().removeIf(entry -> {
            var node = entry.getKey();
            var link = entry.getValue();
            if (!node.getConnections().contains(link)) {
                return true;
            }
            if (link.getOtherSide(node) != requests.get(node)) {
                stale.add(link);
                return true;
            }
            return false;
        });
        for (var old : stale) {
            old.destroy();
        }
        HUBS.entrySet().removeIf(entry -> {
            if (activeHubs.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().destroy();
            return true;
        });
        requests.forEach((node, target) -> {
            if (target != null && node != target && !LINKS.containsKey(node)
                    && node.getConnections().stream().noneMatch(c -> c.getOtherSide(node) == target)) {
                LINKS.put(node, GridHelper.createConnection(node, target));
            }
        });
        for (var node : nodes) {
            if (node.getOwner() instanceof RadioTile radio) {
                boolean primary = radio.master() && MASTERS.get(channel(node)) == node;
                radio.setLinkState(primary || LINKS.containsKey(node));
            }
        }
    }

    private static IManagedGridNode createHub(WorldServer level) {
        var hub = GridHelper.createManagedNode(new LabelHub(), (host, node) -> {})
                .setFlags(GridFlags.DENSE_CAPACITY).setIdlePowerUsage(0).setInWorldNode(false);
        hub.create(level, null);
        return hub;
    }

    private static Channel channel(IGridNode node) {
        Object host = node.getOwner();
        if (host instanceof RadioTile radio) {
            return radio.frequency() == 0 ? null : new Channel(radio.namespace(), radio.frequency());
        }
        return null;
    }

    private static boolean inRange(IGridNode node, IGridNode master) {
        if (PlusConfig.wirelessCrossDimEnable) {
            return true;
        }
        double range = PlusConfig.wirelessMaxRange;
        return node.getLevel() == master.getLevel()
                && ((RadioTile) node.getOwner()).getPos().distanceSq(((RadioTile) master.getOwner()).getPos()) <= range * range;
    }

    private record Channel(String namespace, long number) {}
    private static final class LabelHub {}
}
