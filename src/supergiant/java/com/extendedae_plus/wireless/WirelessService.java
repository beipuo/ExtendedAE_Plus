package com.extendedae_plus.wireless;

import ae2.api.networking.IGridNode;
import ae2.api.networking.IGridService;
import ae2.api.networking.IGridServiceProvider;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.PlusConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Grid callbacks only update membership. Physical links are reconciled after the
 * AE tick, since creating a connection can merge grids and re-enter addNode.
 */
@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID)
public final class WirelessService implements IGridService, IGridServiceProvider {
    private static final Map<IGridNode, WirelessService> ENDPOINTS = new LinkedHashMap<>();
    private static final Map<Long, Integer> ONLINE = new HashMap<>();
    private static final Map<Channel, IGridNode> MASTERS = new HashMap<>();
    private static int countdown;

    @Override
    public void addNode(IGridNode node, NBTTagCompound data) {
        AutoLinks.restore(node, data);
        if (node.getOwner() instanceof RadioTile) {
            ENDPOINTS.put(node, this);
            requestRefresh();
        }
    }

    @Override
    public void saveNodeData(IGridNode node, NBTTagCompound data) {
        AutoLinks.save(node, data);
    }

    @Override
    public void removeNode(IGridNode node) {
        AutoLinks.removed(node);
        if (ENDPOINTS.remove(node, this)) {
            requestRefresh();
        }
    }

    public static void clear() {
        AutoLinks.clear();
        ENDPOINTS.clear();
        ChannelPool.clear();
        ONLINE.clear();
        MASTERS.clear();
        countdown = 0;
    }

    static void requestRefresh() {
        countdown = 0;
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

        var radios = new ArrayList<RadioTile>();
        var targets = new HashMap<UUID, RadioTile>();
        var pools = new IdentityHashMap<RadioTile, ChannelPool>();
        var senders = new HashMap<Channel, IGridNode>();
        var channels = new LinkedHashMap<RadioTile, Channel>();
        ONLINE.clear();
        for (var node : ENDPOINTS.keySet()) {
            var radio = (RadioTile) node.getOwner();
            if (radio.isInvalid() || radio.getGridNode() != node) continue;
            radios.add(radio);
            targets.put(radio.id(), radio);
            var pool = ChannelPool.discover(radio);
            if (pool != null) pools.put(radio, pool);
            if (radio.isLabeled()) {
                if (radio.label().isEmpty()) continue;
                long id = Labels.get(radio.getWorld()).resolve(radio.namespace(), radio.label());
                if (id == 0 || id != radio.frequency()) {
                    radio.setLabel("", 0);
                    continue;
                }
            }
            if (radio.frequency() == 0) continue;
            var channel = new Channel(radio.namespace(), radio.frequency(), radio.isLabeled());
            channels.put(radio, channel);
            // A controller contact always belongs to its local grid. Only a configured
            // transmitter (or an automatically elected label owner) may export it.
            if (pool != null && (radio.isLabeled() || radio.master())) {
                if (MASTERS.get(channel) == node) senders.put(channel, node);
                else senders.putIfAbsent(channel, node);
            }
        }
        MASTERS.clear();
        MASTERS.putAll(senders);
        channels.forEach((radio, channel) -> {
            var source = senders.get(channel);
            if (source == null) return;
            if (source != radio.getGridNode()) {
                if (pools.containsKey(radio) || ChannelPool.touchesController(radio)
                        || (!radio.isLabeled() && radio.master()) || !inRange(radio.getGridNode(), source)) return;
                pools.put(radio, pools.get((RadioTile) source.getOwner()));
            }
            if (radio.isLabeled()) ONLINE.merge(channel.number(), 1, Integer::sum);
        });
        ChannelPool.refresh(radios, pools, targets);
    }

    private static boolean inRange(IGridNode node, IGridNode master) {
        if (PlusConfig.wirelessCrossDimEnable) {
            return true;
        }
        double range = PlusConfig.wirelessMaxRange;
        return node.getLevel() == master.getLevel()
                && ((RadioTile) node.getOwner()).getPos().distanceSq(((RadioTile) master.getOwner()).getPos()) <= range * range;
    }

    private record Channel(String namespace, long number, boolean labeled) {}
}
