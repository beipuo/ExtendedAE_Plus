package com.extendedae_plus.mixin;

import ae2.tile.misc.TileCrystalAssembler;
import com.extendedae_plus.crystal.SuperCrystalAssembler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileCrystalAssembler.class, remap = false)
public abstract class CrystalAssemblerMixin {
    @Inject(method = "getParallelLimit", at = @At("RETURN"), cancellable = true)
    private void eaep$superParallel(CallbackInfoReturnable<Integer> result) {
        if ((Object) this instanceof SuperCrystalAssembler) {
            result.setReturnValue(Math.max(64, result.getReturnValue()));
        }
    }
}
