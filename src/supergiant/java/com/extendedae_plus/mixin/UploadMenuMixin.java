package com.extendedae_plus.mixin;

import ae2.container.guisync.GuiSync;
import ae2.container.me.patternencode.ContainerProviderSelection;
import ae2.container.me.patternencode.ProviderSelectionSession;
import com.extendedae_plus.upload.UploadPreferences;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ContainerProviderSelection.class, remap = false)
public abstract class UploadMenuMixin implements UploadPreferences.Menu {
    @Shadow protected ProviderSelectionSession providerSelectionSession;
    @Unique @GuiSync(2160) private boolean eaep$grouped;
    @Unique @GuiSync(2161) private boolean eaep$auto;

    @Inject(method = "initProviderSelection", at = @At("RETURN"))
    private void eaep$init(CallbackInfo ci) {
        if (!((ContainerProviderSelection) (Object) this).isClientSide()) eaep$sync();
    }

    @Unique
    private void eaep$sync() {
        var settings = ((UploadPreferences.Directory) (Object) providerSelectionSession).eaep$preferences();
        eaep$grouped = settings.grouped();
        eaep$auto = settings.auto();
    }

    @Override
    public boolean eaep$grouped() { return eaep$grouped; }

    @Override
    public boolean eaep$auto() { return eaep$auto; }

    @Override
    public void eaep$change(int action, NBTTagCompound data) {
        ((UploadPreferences.Directory) (Object) providerSelectionSession).eaep$change(action, data);
        eaep$sync();
    }
}
