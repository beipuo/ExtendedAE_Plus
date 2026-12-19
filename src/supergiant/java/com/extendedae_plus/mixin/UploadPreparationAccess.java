package com.extendedae_plus.mixin;

import ae2.api.inventories.InternalInventory;
import ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadPreparation;
import ae2.helpers.patternprovider.PatternContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ProcessingPatternUploadPreparation.class, remap = false)
public interface UploadPreparationAccess {
    @Accessor("container")
    PatternContainer eaep$container();

    @Accessor("inventory")
    InternalInventory eaep$inventory();

    @Accessor("encodedPattern")
    net.minecraft.item.ItemStack eaep$encodedPattern();

    @Accessor("slot")
    int eaep$slot();
}
