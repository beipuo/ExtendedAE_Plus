package com.extendedae_plus.wireless;

import ae2.api.parts.IPartHost;
import ae2.api.integrations.theoneprobe.TopIntegration;
import com.extendedae_plus.cutter.CutterTile;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

public final class PlusProbeIntegration implements TopIntegration, IProbeInfoProvider {
    @Override
    public void register(ITheOneProbe top) {
        top.registerProvider(this);
    }

    @Override
    public String getID() {
        return "extendedae_plus:devices";
    }

    @Override
    public void addProbeInfo(ProbeMode mode, IProbeInfo info, EntityPlayer player,
            World world, IBlockState state, IProbeHitData hit) {
        if (world.isRemote || !world.isBlockLoaded(hit.getPos())) return;
        var tile = world.getTileEntity(hit.getPos());
        if (tile == null) return;
        if (!(tile instanceof RadioTile)) {
            var part = tile instanceof IPartHost host && hit.getHitVec() != null
                    ? host.selectPartWorld(hit.getHitVec()).part() : null;
            var node = tile instanceof IPartHost ? (part == null ? null : part.getGridNode()) : AutoLinks.blockNode(tile);
            var radio = AutoLinks.connectedRadio(node);
            if (radio != null) line(info, "wireless", radio.frequency());
            else if (AutoLinks.pending(node)) line(info, "waiting");
        }
        switch (tile) {
            case RadioTile radio -> addRadioInfo(info, radio, player.isSneaking() || mode == ProbeMode.EXTENDED);
            case CutterTile cutter when cutter.getProgressPercent() > 0 ->
                info.progress(cutter.getProgressPercent(), 100);
            case null, default -> { }
        }
    }

    private static void addRadioInfo(IProbeInfo info, RadioTile radio, boolean expanded) {
        if (radio.isLabeled()) {
            if (!radio.label().isEmpty()) line(info, "label", radio.label());
        } else {
            line(info, "frequency", radio.frequency());
            line(info, radio.master() ? "transmit" : "receive");
            if (radio.locked()) line(info, "locked");
        }
        line(info, radio.linked() ? "linked" : "unlinked");
        var usage = radio.usage();
        line(info, "channels", usage.channels() + " / " + limit(usage.capacity()));
        if (usage.remote()) line(info, "local", usage.local());
        else if (usage.capacity() > 0) line(info, "receivers", usage.receivers());
        line(info, "wireless_devices", usage.devices());
        if (expanded) {
            if (usage.remote()) line(info, "source_faces");
            for (var side : EnumFacing.values()) {
                var face = usage.faces().get(side);
                if (face == null) continue;
                line(info, "face." + side.getName(), face.used(), limit(face.capacity()));
            }
            if (usage.faces().isEmpty()) line(info, "no_faces");
            line(info, "local_load", usage.wireless(), usage.wired());
            if (!usage.remote()) line(info, "remote_load", Math.max(0, usage.channels() - usage.local()));
            line(info, "remaining", usage.capacity() == Integer.MAX_VALUE ? "∞"
                    : Integer.toString(Math.max(0, usage.capacity() - usage.channels())));
            line(info, usage.remote() ? "queued" : "pool_queued", usage.waiting());
        }
    }

    private static String limit(int capacity) {
        return capacity == Integer.MAX_VALUE ? "∞" : Integer.toString(capacity);
    }

    private static void line(IProbeInfo info, String key, Object... values) {
        info.text(new TextComponentTranslation("extendedae_plus.probe." + key, values));
    }
}

