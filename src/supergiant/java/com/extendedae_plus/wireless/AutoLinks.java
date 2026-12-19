package com.extendedae_plus.wireless;

import ae2.api.implementations.parts.ICablePart;
import ae2.api.networking.GridFlags;
import ae2.api.networking.pathing.ControllerState;
import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridConnection;
import ae2.api.networking.IGridNode;
import ae2.api.parts.IPart;
import ae2.api.parts.IPartHost;
import ae2.me.helpers.IGridConnectedTile;
import ae2.parts.AEBasePart;
import ae2.tile.networking.TileController;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.PlusConfig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID)
public final class AutoLinks {
    private static final String KEY = "eaepWirelessTarget";
    private static final ArrayList<Placement> PENDING = new ArrayList<>();
    private static final Map<IGridNode, Binding> BOUND = new LinkedHashMap<>();
    private static final Map<IGridNode, Link> LIVE = new IdentityHashMap<>();

    private AutoLinks() {}

    private record Placement(World world, BlockPos pos, Block block, TileEntity tile, EnumFacing side,
                             IPart part, UUID player, UUID target, long deadline) {}
    private record Binding(UUID radio, UUID player) {}
    private static final class Link {
        final RadioTile radio;
        final IGridNode port;
        final IGridConnection edge;
        int downstreamChannels;
        int onlineBindings;

        Link(RadioTile radio, IGridNode port, IGridConnection edge) {
            this.radio = radio;
            this.port = port;
            this.edge = edge;
        }

        boolean present(IGridNode node) {
            return node.getConnections().contains(edge);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placedBlock(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof EntityPlayer player) || event.getWorld().isRemote) return;
        if (event instanceof BlockEvent.MultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots()) {
                queue(player, event.getWorld(), snapshot.getPos(), null, null);
            }
        } else {
            queue(player, event.getWorld(), event.getPos(), null, null);
        }
    }

    public static void placedPart(EntityPlayer player, TileEntity host, EnumFacing side, IPart part) {
        if (host != null && !(part instanceof ICablePart)) {
            queue(player, host.getWorld(), host.getPos(), side, part);
        }
    }

    private static void queue(EntityPlayer player, World world, BlockPos pos, EnumFacing side, IPart part) {
        if (!(player instanceof EntityPlayerMP) || player instanceof FakePlayer || player.isSpectator()
                || world == null || world.isRemote) return;
        var state = world.getBlockState(pos);
        if (part == null && !state.getBlock().hasTileEntity(state)) return;
        var id = ChannelCard.select(player);
        if (id != null) PENDING.add(new Placement(world, pos.toImmutable(), state.getBlock(),
                world.getTileEntity(pos), side, part, player.getUniqueID(), id, world.getTotalWorldTime() + 40));
    }

    static IGridNode blockNode(TileEntity tile) {
        if (tile instanceof IGridConnectedTile device) return device.getGridNode();
        var host = GridHelper.getNodeHost(tile.getWorld(), tile.getPos());
        if (host == null) return null;
        IGridNode result = null;
        for (var side : EnumFacing.values()) {
            var node = host.getGridNode(side);
            if (node == null) continue;
            if (result != null && result != node) return null;
            result = node;
        }
        return result;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        PENDING.removeIf(AutoLinks::bindWhenReady);
    }

    private static boolean bindWhenReady(Placement placement) {
        var world = placement.world;
        if (!world.isBlockLoaded(placement.pos) || world.getTotalWorldTime() > placement.deadline
                || world.getBlockState(placement.pos).getBlock() != placement.block) return true;
        var tile = world.getTileEntity(placement.pos);
        if (tile == null) return false;
        if (tile.isInvalid() || (placement.tile != null && placement.tile != tile)
                || tile instanceof TileController || tile instanceof RadioTile
                || (placement.part == null && tile instanceof IPartHost)) return true;
        if (placement.part != null && (!(tile instanceof IPartHost host)
                || host.getPart(placement.side) != placement.part)) return true;
        var node = placement.part == null ? blockNode(tile) : placement.part.getGridNode();
        if (node == null) return false;
        if (node.getOwner() instanceof ICablePart || node.getOwner() instanceof RadioTile
                || node.getOwner() instanceof TileController || BOUND.containsKey(node)) return true;
        BOUND.put(node, new Binding(placement.target, placement.player));
        tile.markDirty();
        WirelessService.requestRefresh();
        return true;
    }

    // AE2 saves service data both to disk and when moving a node between grids.
    static void save(IGridNode node, NBTTagCompound data) {
        var binding = BOUND.get(node);
        if (binding == null) return;
        var tag = new NBTTagCompound();
        tag.setUniqueId("radio", binding.radio);
        tag.setUniqueId("player", binding.player);
        data.setTag(KEY, tag);
    }

    static void restore(IGridNode node, NBTTagCompound data) {
        if (data == null || !data.hasKey(KEY, 10)) return;
        var tag = data.getCompoundTag(KEY);
        if (tag.hasUniqueId("radio") && tag.hasUniqueId("player")) {
            BOUND.put(node, new Binding(tag.getUniqueId("radio"), tag.getUniqueId("player")));
            WirelessService.requestRefresh();
        }
    }

    static void removed(IGridNode node) {
        if (BOUND.remove(node) != null) WirelessService.requestRefresh();
    }

    static void clear() {
        PENDING.clear();
        BOUND.clear();
        LIVE.clear();
    }

    // Follow the device side only. A cable or another machine is not itself a second supply.
    // Never traverse the radio edge into the upstream grid.
    private static int downstream(IGridNode root, Link link) {
        var excluded = link == null ? null : link.edge;
        if (excluded != null && root.getConnections().size() == 1) {
            link.onlineBindings = root.isOnline() ? 1 : 0;
            return root.hasFlag(GridFlags.REQUIRE_CHANNEL) && root.isOnline() ? 1 : 0;
        }
        var queue = new ArrayDeque<IGridNode>();
        var visited = new IdentityHashMap<IGridNode, Boolean>();
        queue.add(root);
        visited.put(root, true);
        int demand = 0, online = 0;
        while (!queue.isEmpty()) {
            var node = queue.removeFirst();
            if (node.getOwner() instanceof TileController || RadioTile.isRadioNode(node)) return -1;
            if (link != null && node.isOnline()) {
                if (node.hasFlag(GridFlags.REQUIRE_CHANNEL)) demand++;
                var binding = BOUND.get(node);
                if (binding != null && link.radio.id().equals(binding.radio)) online++;
            }
            for (var edge : node.getConnections()) {
                if (edge == excluded) continue;
                var other = edge.getOtherSide(node);
                if (RadioTile.isRadioNode(other) || other.getOwner() instanceof TileController) return -1;
                if (visited.put(other, true) == null) queue.addLast(other);
            }
        }
        if (link != null) link.onlineBindings = online;
        return demand;
    }

    static boolean pending(IGridNode node) {
        return node != null && BOUND.containsKey(node) && !node.isOnline();
    }

    static RadioTile connectedRadio(IGridNode node) {
        var link = LIVE.get(node);
        return link != null && link.present(node) && node.isOnline() ? link.radio : null;
    }

    private static boolean allowed(IGridNode node, Binding binding, RadioTile radio) {
        if (radio == null || !radio.accepts(binding.player)) return false;
        if (PlusConfig.wirelessCrossDimEnable) return true;
        var tile = node.getOwner() instanceof AEBasePart part ? part.getTileEntity()
                : node.getOwner() instanceof TileEntity owner ? owner : null;
        double range = PlusConfig.wirelessMaxRange;
        return tile != null && node.getLevel() == radio.getWorld()
                && tile.getPos().distanceSq(radio.getPos()) <= range * range;
    }

    static void refresh(Iterable<IGridNode> radios) {
        var targets = new HashMap<UUID, RadioTile>();
        for (var node : radios) {
            var radio = (RadioTile) node.getOwner();
            targets.put(radio.id(), radio);
        }

        // Connections can move nodes between grids, invoking removeNode/addNode synchronously.
        for (var node : new ArrayList<>(LIVE.keySet())) {
            var link = LIVE.get(node);
            var binding = BOUND.get(node);
            if (!link.present(node)) {
                LIVE.remove(node);
            } else if (binding == null || targets.get(binding.radio) != link.radio
                    || !allowed(node, binding, link.radio) || !link.radio.available(link.port)
                    || !link.radio.isInput(link.port)) {
                LIVE.remove(node);
                link.edge.destroy();
            } else {
                int used = downstream(node, link);
                if (used < 0) {
                    LIVE.remove(node);
                    link.edge.destroy();
                } else {
                    link.downstreamChannels = used;
                }
            }
        }
        var reserved = new IdentityHashMap<IGridNode, Integer>();
        var blocked = java.util.Collections.newSetFromMap(new IdentityHashMap<ae2.api.networking.IGrid, Boolean>());
        for (var node : new ArrayList<>(BOUND.keySet())) {
            var binding = BOUND.get(node);
            if (binding == null || LIVE.containsKey(node)) continue;
            var radio = targets.get(binding.radio);
            if (!allowed(node, binding, radio)) continue;
            // Reconnect isolated downstream clusters after a reload. Leave powered networks alone.
            if (node.grid().size() > 1 && (node.isPowered()
                    || node.grid().getPathingService().getControllerState() != ControllerState.NO_CONTROLLER
                    || blocked.contains(node.grid()))) continue;
            if (node.grid().size() > 1 && downstream(node, null) < 0) {
                blocked.add(node.grid());
                continue;
            }
            var port = radio.selectPort(reserved);
            if (port == null || port.grid() == node.grid()) continue;
            var edge = GridHelper.createConnection(node, port);
            LIVE.put(node, new Link(radio, port, edge));
            if (node.hasFlag(GridFlags.REQUIRE_CHANNEL)) reserved.merge(port, 1, Integer::sum);
        }

        var waiting = new IdentityHashMap<RadioTile, Integer>();
        for (var entry : BOUND.entrySet()) {
            var radio = targets.get(entry.getValue().radio);
            if (radio != null && !entry.getKey().isOnline()) waiting.merge(radio, 1, Integer::sum);
        }
        for (var radio : targets.values()) radio.updateUsage(waiting.getOrDefault(radio, 0));
    }

    record Traffic(int devices, int used, int raw, int required) {}

    // Read physical AE links even while a node is moving between grid service instances.
    static Traffic traffic(RadioTile radio, IGridNode port) {
        boolean routed = port.grid().getPathingService().getControllerState() == ControllerState.CONTROLLER_ONLINE;
        int devices = 0, used = 0, raw = 0, required = 0;
        for (var edge : port.getConnections()) {
            if (edge.isInWorld()) continue;
            var device = edge.getOtherSide(port);
            var link = LIVE.get(device);
            if (link == null || link.radio != radio || link.edge != edge || link.port != port) continue;
            if (routed) raw += edge.getUsedChannels();
            devices += link.onlineBindings;
            if (device.isOnline()) {
                if (device.hasFlag(GridFlags.REQUIRE_CHANNEL)) required++;
            }
            // Zero is a valid routed reading. Ad-hoc edges all report the grid total.
            used += routed ? edge.getUsedChannels() : link.downstreamChannels;
        }
        return new Traffic(devices, used, raw, required);
    }
}
