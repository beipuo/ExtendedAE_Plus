package com.extendedae_plus.client;

import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.matrix.MatrixBuilder;
import com.extendedae_plus.matrix.UltimateBlueprint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID, value = Side.CLIENT)
public final class MatrixPreview {
    private MatrixPreview() {}

    @SubscribeEvent
    public static void render(RenderWorldLastEvent event) {
        var minecraft = Minecraft.getMinecraft();
        var player = minecraft.player;
        var camera = minecraft.getRenderViewEntity();
        if (player == null || camera == null) return;
        var origin = MatrixBuilder.previewOrigin(player.getHeldItemMainhand(), player.dimension);
        if (origin == null) origin = MatrixBuilder.previewOrigin(player.getHeldItemOffhand(), player.dimension);
        if (origin == null) return;
        float partial = event.getPartialTicks();
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial;
        var bounds = new AxisAlignedBB(origin, origin.add(UltimateBlueprint.SIZE)).offset(-x, -y, -z);
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        try {
            RenderGlobal.drawSelectionBoundingBox(bounds, 0.30F, 0.85F, 1.0F, 1.0F);
        } finally {
            GlStateManager.depthMask(true);
            GlStateManager.enableTexture2D();
        }
    }
}
