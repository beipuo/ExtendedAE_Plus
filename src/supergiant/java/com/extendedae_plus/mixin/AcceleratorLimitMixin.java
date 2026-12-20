package com.extendedae_plus.mixin;

import ae2.me.cluster.implementations.CraftingCPUCluster;
import ae2.tile.crafting.ICraftingCPUTileEntity;
import com.extendedae_plus.AcceleratorTier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = CraftingCPUCluster.class, remap = false)
public abstract class AcceleratorLimitMixin {
    // Keep AE2S's per-block validation for every other CPU component.
    @ModifyConstant(method = "addTileEntity", constant = @Constant(intValue = 16), require = 1)
    private int eaep$threadLimit(int limit, ICraftingCPUTileEntity tile) {
        return tile.getCraftingUnitDefinition() instanceof AcceleratorTier tier
                ? Math.max(limit, tier.acceleratorThreads()) : limit;
    }
}
