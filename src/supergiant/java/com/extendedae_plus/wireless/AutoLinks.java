package com.extendedae_plus.wireless;

import ae2.api.implementations.parts.ICablePart;
import ae2.api.networking.GridHelper;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID)
public final class AutoLinks {
    private static final String KEY = "eaepWirelessTarget";
    private static final ArrayList<Placement> PENDING = new ArrayList<>();
    private static final Map<IGridNode, Binding> BOUND = new LinkedHashMap<>();
    private AutoLinks() {}

    private record Placement(World world, BlockPos pos, Block block, TileEntity tile, EnumFacing side,
                             IPart part, UUID player, UUID target, long deadline) {}
    private record Binding(UUID radio, UUID player) {}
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
    }

    static boolean pending(IGridNode node) {
        return node != null && BOUND.containsKey(node) && !node.isOnline();
    }

    static RadioTile connectedRadio(IGridNode node) {
        return node != null && node.isOnline() ? ChannelPool.connectedRadio(node) : null;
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

    record Target(RadioTile radio, boolean allowed) {}

    static Map<IGridNode, Target> collect(Map<UUID, RadioTile> targets) {
        var result = new LinkedHashMap<IGridNode, Target>();
        BOUND.forEach((node, binding) -> {
            var radio = targets.get(binding.radio);
            if (radio != null) result.put(node, new Target(radio, allowed(node, binding, radio)));
        });
        return result;
    }
}
