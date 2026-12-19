package com.extendedae_plus.mixin;

import ae2.container.guisync.GuiSync;
import ae2.container.implementations.ContainerPatternProvider;
import com.extendedae_plus.provider.BatchSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ContainerPatternProvider.class, remap = false)
public abstract class ProviderMenuMixin implements BatchSettings.View {
    @Unique @GuiSync(2130) public boolean eaep$batchEnabled;
    @Unique @GuiSync(2131) public int eaep$inputLimit;

    @Inject(method = "broadcastChanges", at = @At("HEAD"))
    private void eaep$sync(CallbackInfo ci) {
        var menu = (ContainerPatternProvider) (Object) this;
        if (!menu.isClientSide()) {
            var batch = BatchSettings.get(menu.getLogic());
            eaep$batchEnabled = batch.enabled();
            eaep$inputLimit = batch.inputLimit();
        }
    }

    @Override
    public BatchSettings eaep$settings() {
        return new BatchSettings(eaep$batchEnabled, eaep$inputLimit);
    }
}
