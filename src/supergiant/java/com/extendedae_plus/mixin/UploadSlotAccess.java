package com.extendedae_plus.mixin;

import ae2.container.me.patternencode.PatternProviderUploadService;
import ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadPreparation;
import ae2.helpers.patternprovider.PatternContainer;
import ae2.helpers.patternprovider.PatternInventory.Transfer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = PatternProviderUploadService.class, remap = false)
public interface UploadSlotAccess {
    @Invoker("findUploadSlot")
    static ProcessingPatternUploadPreparation eaep$findSlot(PatternContainer container, Transfer transfer) {
        throw new AssertionError();
    }
}
