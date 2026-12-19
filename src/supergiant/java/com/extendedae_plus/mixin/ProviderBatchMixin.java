package com.extendedae_plus.mixin;

import ae2.api.crafting.IPatternDetails;
import ae2.helpers.patternprovider.PatternProviderLogic;
import com.extendedae_plus.provider.BatchSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PatternProviderLogic.class, remap = false)
public abstract class ProviderBatchMixin implements BatchSettings.Host {
    @Unique private BatchSettings eaep$batch = BatchSettings.defaults();

    @Override
    public BatchSettings eaep$getBatch() {
        return eaep$batch;
    }

    @Override
    public void eaep$setBatch(BatchSettings settings) {
        eaep$batch = settings;
    }

    @Inject(method = {"writeToNBT", "exportSettings"}, at = @At("RETURN"))
    private void eaep$write(NBTTagCompound tag, CallbackInfo ci) {
        eaep$batch.write(tag);
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"))
    private void eaep$read(NBTTagCompound tag, CallbackInfo ci) {
        eaep$batch = BatchSettings.read(tag, BatchSettings.defaults());
    }

    @Inject(method = "importSettings", at = @At("RETURN"))
    private void eaep$import(NBTTagCompound tag, EntityPlayer player, CallbackInfo ci) {
        BatchSettings.read(tag, eaep$batch).apply((PatternProviderLogic) (Object) this);
    }

    @Inject(method = "canMergePatternPush", at = @At("HEAD"), cancellable = true)
    private void eaep$allowMerge(IPatternDetails pattern, CallbackInfoReturnable<Boolean> cir) {
        if (!eaep$batch.enabled()) cir.setReturnValue(false);
    }

    // Limit the requested amount before AE2S simulates delivery and records its pending push.
    @ModifyVariable(method = "getMaxPatternPushMultiplier", at = @At("HEAD"), argsOnly = true, index = 2)
    private int eaep$limit(int amount, IPatternDetails pattern, int requested) {
        return eaep$batch.limit(((PatternProviderLogic) (Object) this).getGrid(), pattern, amount);
    }
}
