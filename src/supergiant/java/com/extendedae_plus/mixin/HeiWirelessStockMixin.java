package com.extendedae_plus.mixin;

import ae2.api.stacks.AmountFormat;
import ae2.client.gui.me.common.GuiMEStorage;
import ae2.client.gui.me.common.Repo;
import ae2.helpers.WirelessTerminalGuiHost;
import ae2.integration.modules.hei.GenericIngredientHelper;
import mezz.jei.render.IngredientListSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.Rectangle;
import java.util.List;

@Pseudo
@Mixin(targets = "mezz.jei.render.IngredientListBatchRenderer", remap = false)
public abstract class HeiWirelessStockMixin {
    @Shadow @Final protected List<List<IngredientListSlot>> slots;

    // Run after both HEI's buffered and direct paths, outside its cached framebuffer.
    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void eaep$renderStock(Minecraft mc, CallbackInfo ci) {
        if (!(mc.currentScreen instanceof GuiMEStorage<?> screen)) return;
        var menu = screen.getContainer();
        if (!(menu.getHost() instanceof WirelessTerminalGuiHost<?>)
                || !menu.getLinkStatus().connected() || !(menu.getClientRepo() instanceof Repo repo)) return;

        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.disableDepth();
            GlStateManager.disableLighting();
            GlStateManager.disableBlend();
            GlStateManager.scale(0.5F, 0.5F, 1.0F);
            for (var row : slots) {
                for (var slot : row) {
                    var renderer = slot.getIngredientRenderer();
                    if (slot.isBlocked() || renderer == null) continue;
                    var stack = GenericIngredientHelper.ingredientToStack(renderer.getElement().getIngredient());
                    if (stack == null) continue;
                    var entry = repo.getByKey(stack.what());
                    if (entry == null) continue;
                    if (entry.storedAmount() > 0) {
                        String amount = stack.what().formatAmount(entry.storedAmount(), AmountFormat.SLOT);
                        eaep$drawAmount(mc.fontRenderer, slot.getArea(), amount, 0xFFFFFF);
                    }
                    if (entry.craftable()) {
                        var area = slot.getArea();
                        mc.fontRenderer.drawStringWithShadow("+", (area.x + 1) * 2, (area.y + 1) * 2, 0x66FF88);
                    }
                }
            }
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.color(1, 1, 1, 1);
            if (blend) GlStateManager.enableBlend();
            if (lighting) GlStateManager.enableLighting();
            if (depth) GlStateManager.enableDepth();
        }
    }

    @Unique
    private static void eaep$drawAmount(FontRenderer font, Rectangle area, String text, int color) {
        int width = font.getStringWidth(text);
        float scale = Math.min(1F, (area.width - 2) * 2F / Math.max(1, width));
        GlStateManager.pushMatrix();
        GlStateManager.translate((area.x + area.width - 1) * 2F, (area.y + area.height - 1) * 2F, 0);
        GlStateManager.scale(scale, scale, 1);
        font.drawStringWithShadow(text, -width, -font.FONT_HEIGHT, color);
        GlStateManager.popMatrix();
    }
}
