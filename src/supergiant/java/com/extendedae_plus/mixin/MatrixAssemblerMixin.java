package com.extendedae_plus.mixin;

import ae2.api.inventories.InternalInventory;
import ae2.helpers.patternprovider.PatternInventory;
import ae2.tile.crafting.TileMolecularAssembler;
import com.extendedae_plus.matrix.MatrixInventoryAccess;
import com.extendedae_plus.matrix.MatrixTile;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileMolecularAssembler.class, remap = false)
public abstract class MatrixAssemblerMixin implements MatrixInventoryAccess {
    @Final @Mutable @Shadow private PatternInventory patternInventory;
    @Final @Mutable @Shadow private InternalInventory terminalPatternInventory;
    @Shadow private long terminalContentsVersion;

    @Override
    public void eaep$ensurePatternCapacity(int capacity) {
        if (capacity <= patternInventory.size()) return;
        var assembler = (TileMolecularAssembler) (Object) this;
        var replacement = new PatternInventory(assembler, capacity, true, assembler::getWorld, assembler::getGrid);
        var saved = new net.minecraft.nbt.NBTTagCompound();
        patternInventory.writeToNBT(saved, "patterns");
        replacement.readFromNBT(saved, "patterns");
        patternInventory = replacement;
        terminalPatternInventory = replacement.new Active(
                () -> patternInventory == replacement ? assembler.getActivePatternSlots() : 0,
                () -> terminalContentsVersion);
    }

    @Inject(method = "getParallelLimit()I", at = @At("HEAD"), cancellable = true)
    private void eaep$matrixParallel(CallbackInfoReturnable<Integer> result) {
        if ((Object) this instanceof MatrixTile matrix) result.setReturnValue(matrix.parallel());
    }

    @Inject(method = "getSpeedPerTick()I", at = @At("HEAD"), cancellable = true)
    private void eaep$matrixSpeed(CallbackInfoReturnable<Integer> result) {
        if ((Object) this instanceof MatrixTile matrix) result.setReturnValue(matrix.speedPerTick());
    }
}
