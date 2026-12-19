package com.extendedae_plus.mixin;

import ae2.client.gui.me.patternaccess.PatternContainerEntry;
import com.extendedae_plus.matrix.MatrixStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = PatternContainerEntry.class, remap = false)
public abstract class MatrixTerminalEntryMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 4096))
    private int eaep$inventorySize(int original) {
        return MatrixStructure.MAX_PATTERN_SLOTS;
    }
}
