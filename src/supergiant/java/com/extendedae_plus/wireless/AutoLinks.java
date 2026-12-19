package com.extendedae_plus.wireless;

import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IInWorldGridNodeHost;
import ae2.api.parts.IPart;
import com.extendedae_plus.Content;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.UUID;

@Mod.EventBusSubscriber
public final class AutoLinks {
    private AutoLinks() {}

    @SubscribeEvent
    public static void placedBlock(BlockEvent.EntityPlaceEvent event) {
        if (event.getWorld().isRemote || !(event.getEntity() instanceof EntityPlayer player)) return;
        placed(player, event.getWorld(), event.getPos());
    }

    public static void placedPart(EntityPlayer player, TileEntity host, EnumFacing side, IPart part) {
        if (host != null) placed(player, host.getWorld(), host.getPos());
    }

    static void placed(EntityPlayer player, World world, BlockPos pos) {
        UUID id = ChannelCard.select(player);
        if (id == null) return;
        var target = WirelessService.findRadio(world, id);
        if (target == null) return;
        var host = GridHelper.getNodeHost(world, pos);
        if (host == null) return;
        IGridNode node = host.getGridNode(null);
        if (node == null || node.getOwner() instanceof RadioTile) return;
        if (target.getGridNode() == null || !target.mayConfigure(player)) return;
        if (node.getConnections().stream().anyMatch(c -> c.getOtherSide(node) == target.getGridNode())) return;
        try {
            GridHelper.createConnection(node, target.getGridNode());
        } catch (RuntimeException ignored) {
            // AE2 may still be initializing the placed node. The regular refresh retries it.
        }
    }
}
