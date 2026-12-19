package com.extendedae_plus.wireless;

import ae2.api.integrations.theoneprobe.TopIntegration;
import com.extendedae_plus.cutter.CutterTile;
import com.extendedae_plus.matrix.MatrixTile;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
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
        switch (world.getTileEntity(hit.getPos())) {
            case RadioTile radio -> addRadioInfo(info, radio);
            case MatrixTile matrix -> {
                int slots = matrix.getActivePatternSlots();
                if (slots > 0) {
                    line(info, "matrix", slots, matrix.parallel());
                }
            }
            case CutterTile cutter when cutter.getProgressPercent() > 0 ->
                info.progress(cutter.getProgressPercent(), 100);
            case null, default -> { }
        }
    }

    private static void addRadioInfo(IProbeInfo info, RadioTile radio) {
        if (radio.isLabeled()) {
            if (!radio.label().isEmpty()) line(info, "label", radio.label());
        } else {
            line(info, "frequency", radio.frequency());
            line(info, radio.master() ? "transmit" : "receive");
            if (radio.locked()) line(info, "locked");
        }
        line(info, radio.linked() ? "linked" : "unlinked");
        var node = radio.getGridNode();
        if (node != null && node.isActive()) {
            line(info, "channels", node.getUsedChannels());
        }
    }

    private static void line(IProbeInfo info, String key, Object... values) {
        info.text(new TextComponentTranslation("extendedae_plus.probe." + key, values));
    }
}
