package com.extendedae_plus.mixin;

import ae2.client.Point;
import ae2.client.gui.GuiRenderLayers;
import ae2.client.gui.Tooltip;
import ae2.client.gui.me.patternaccess.ProviderSelectionOverlay;
import ae2.client.gui.me.patternaccess.ProviderSelectionOverlay.ProviderEntry;
import ae2.client.gui.widgets.AETextField;
import ae2.container.me.patternencode.IProviderSelectionEndpoint;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.upload.UploadPreferences;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.awt.Rectangle;
import java.util.List;

@Mixin(value = ProviderSelectionOverlay.class, remap = false)
public abstract class UploadOverlayMixin {
    @Shadow @Final private IProviderSelectionEndpoint endpoint;
    @Shadow @Final private AETextField searchField;
    @Shadow private boolean visible;
    @Shadow private Rectangle bounds;
    @Shadow private Point getOverlayOrigin() { throw new AssertionError(); }

    @Unique
    private void eaep$send(int action, long id) {
        if (!(endpoint instanceof Container menu)) return;
        var tag = new NBTTagCompound();
        tag.setLong("revision", endpoint.getProviderDirectoryRevision());
        tag.setLong("id", id);
        MenuNetwork.send(menu, action, tag);
    }

    @Inject(method = "moveTextFields", at = @At("RETURN"))
    private void eaep$makeRoom(CallbackInfo ci) {
        if (endpoint instanceof UploadPreferences.Menu) searchField.resize(78, 12);
    }

    @Unique
    private static final ResourceLocation EAEP$UPLOAD_BUTTONS =
            new ResourceLocation("extendedae_plus", "textures/guis/upload_group_buttons.png");

    @Inject(method = "drawAbsoluteLayer", at = @At("RETURN"))
    private void eaep$draw(Rectangle area, Point mouse, CallbackInfo ci) {
        if (!visible || !searchField.getVisible() || !(endpoint instanceof UploadPreferences.Menu prefs)) return;
        var origin = getOverlayOrigin();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0, 0, GuiRenderLayers.FLOATING_WINDOW + 5);
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            Minecraft.getMinecraft().getTextureManager().bindTexture(EAEP$UPLOAD_BUTTONS);
            for (int i = 0; i < 2; i++) {
                Rectangle button = eaep$button(i);
                boolean hover = button.contains(mouse.x() - origin.x(), mouse.y() - origin.y());
                boolean active = i == 0 ? prefs.eaep$grouped() : prefs.eaep$auto();
                int x = origin.x() + button.x, y = origin.y() + button.y;
                Gui.drawModalRectWithCustomSizedTexture(x, y, hover ? 17 : 3, 34, 12, 12, 256, 256);
                Gui.drawModalRectWithCustomSizedTexture(x + 2, y + 2, active ? 20 : 4, 4 + i * 16, 8, 8, 256, 256);
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    @Unique
    private static Rectangle eaep$button(int index) {
        // The shortened search field ends at 81 and the close button begins at 111.
        return new Rectangle(83 + 14 * index, 6, 12, 12);
    }

    @Unique
    private int eaep$control(int x, int y) {
        if (!visible || !searchField.getVisible() || !(endpoint instanceof UploadPreferences.Menu)) return -1;
        if (eaep$button(0).contains(x - bounds.x, y - bounds.y)) return UploadPreferences.GROUP;
        if (eaep$button(1).contains(x - bounds.x, y - bounds.y)) return UploadPreferences.AUTO;
        return -1;
    }

    @Inject(method = "onMouseDown", at = @At("HEAD"), cancellable = true)
    private void eaep$click(Point pos, int button, CallbackInfoReturnable<Boolean> cir) {
        int action = eaep$control(pos.x(), pos.y());
        if (action < 0) return;
        if (button == 0) eaep$send(action, -1);
        cir.setReturnValue(true);
    }

    @Inject(method = "getTooltip", at = @At("HEAD"), cancellable = true)
    private void eaep$tooltip(int x, int y, CallbackInfoReturnable<Tooltip> cir) {
        int action = eaep$control(x, y);
        if (action < 0) return;
        boolean group = action == UploadPreferences.GROUP;
        var prefs = (UploadPreferences.Menu) endpoint;
        boolean enabled = group ? prefs.eaep$grouped() : prefs.eaep$auto();
        var state = new TextComponentTranslation("gui.extendedae_plus." + (enabled ? "on" : "off"));
        cir.setReturnValue(new Tooltip(new TextComponentTranslation(group ? "eaep.upload.group" : "eaep.upload.auto", state),
                new TextComponentTranslation(group ? "eaep.upload.group_help" : "eaep.upload.auto_help")));
    }

    @Inject(method = "getProviderRowTooltip", at = @At("RETURN"))
    private void eaep$hint(ProviderEntry entry, CallbackInfoReturnable<List<ITextComponent>> cir) {
        if (endpoint instanceof UploadPreferences.Menu) cir.getReturnValue().add(new TextComponentTranslation("eaep.upload.pin"));
    }

    @Inject(method = "handleProviderEntryLeftClick", at = @At("HEAD"), cancellable = true)
    private void eaep$pin(@Coerce Object view, ProviderEntry entry, CallbackInfo ci) {
        if (GuiScreen.isAltKeyDown() && endpoint instanceof UploadPreferences.Menu) {
            eaep$send(UploadPreferences.PIN, entry.providerEntryId());
            ci.cancel();
        }
    }
}
