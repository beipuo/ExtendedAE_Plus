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

    @Inject(method = "drawAbsoluteLayer", at = @At("RETURN"))
    private void eaep$draw(Rectangle area, Point mouse, CallbackInfo ci) {
        if (!visible || !searchField.getVisible() || !(endpoint instanceof UploadPreferences.Menu prefs)) return;
        var origin = getOverlayOrigin();
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, GuiRenderLayers.FLOATING_WINDOW + 5);
        for (int i = 0; i < 2; i++) {
            int x = origin.x() + 83 + 14 * i, y = origin.y() + 5;
            boolean active = i == 0 ? prefs.eaep$grouped() : prefs.eaep$auto();
            boolean hover = mouse.x() >= x && mouse.y() >= y && mouse.x() < x + 12 && mouse.y() < y + 13;
            Gui.drawRect(x, y, x + 12, y + 13, hover ? 0xffdad6ed : 0xff888597);
            Gui.drawRect(x + 1, y + 1, x + 11, y + 12, active ? 0xff395e50 : 0xff555562);
            Minecraft.getMinecraft().fontRenderer.drawString(i == 0 ? "G" : "A", x + 3, y + 3, active ? 0xffabffcb : 0xffeeeeee);
        }
        GlStateManager.popMatrix();
    }

    @Unique
    private int eaep$control(int x, int y) {
        if (!visible || !searchField.getVisible() || !(endpoint instanceof UploadPreferences.Menu)) return -1;
        int dx = x - bounds.x - 83, dy = y - bounds.y - 5;
        if (dy < 0 || dy >= 13 || dx < 0 || dx >= 26 || dx % 14 >= 12) return -1;
        return dx < 14 ? UploadPreferences.GROUP : UploadPreferences.AUTO;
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
