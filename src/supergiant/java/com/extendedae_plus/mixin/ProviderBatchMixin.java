package com.extendedae_plus.mixin;

import ae2.api.crafting.IPatternDetails;
import ae2.api.stacks.KeyCounter;
import ae2.helpers.patternprovider.PatternProviderLogic;
import ae2.parts.p2p.PatternProviderP2PTunnelPart;
import java.util.function.Function;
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

    // Fixed inputs and interchangeable inputs take separate paths in 1.2.6.
    @ModifyVariable(method = "getMaxPatternPushMultiplier", at = @At("HEAD"), argsOnly = true, index = 2)
    private int eaep$limit(int amount, IPatternDetails pattern, int requested) {
        return eaep$batch.limit(((PatternProviderLogic) (Object) this).getGrid(), pattern, amount, false);
    }

    @ModifyVariable(method = "selectInputs", at = @At("HEAD"), argsOnly = true, index = 2)
    private int eaep$limitAlternatives(int amount, IPatternDetails pattern, int requested, Function<?, ?> preview) {
        return eaep$batch.limit(((PatternProviderLogic) (Object) this).getGrid(), pattern, amount, true);
    }

    @Inject(method = "selectInputs", at = @At("RETURN"), cancellable = true)
    private void eaep$selectedLimit(CallbackInfoReturnable<PatternProviderLogic.InputSelection> cir) {
        var choice = cir.getReturnValue();
        if (choice == null || choice.limit() <= 1) return;
        int limit = eaep$batch.selectedLimit(choice.inputs(), 1, choice.limit());
        if (limit < choice.limit()) cir.setReturnValue(new PatternProviderLogic.InputSelection(choice.inputs(), limit));
    }

    // The outer provider already divided its budget among providers. A tunnel
    // must not divide it again or keep a reservation for a later delivery.
    @ModifyVariable(method = "getMaxPatternPushMultiplierThroughP2P", at = @At("HEAD"), argsOnly = true, index = 4)
    private int eaep$limitTunnel(int amount, PatternProviderP2PTunnelPart tunnel,
                                 IPatternDetails pattern, KeyCounter[] inputs, int requested) {
        return eaep$batch.selectedLimit(inputs, 1, amount);
    }

    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true)
    private void eaep$checkBatch(IPatternDetails pattern, KeyCounter[] inputs, int copies,
                                 CallbackInfoReturnable<Boolean> cir) {
        if (copies > eaep$batch.selectedLimit(inputs, copies, copies)) cir.setReturnValue(false);
    }

    @Inject(method = "pushPatternThroughP2P", at = @At("HEAD"), cancellable = true)
    private void eaep$checkTunnel(PatternProviderP2PTunnelPart tunnel, IPatternDetails pattern,
                                  KeyCounter[] inputs, int copies, CallbackInfoReturnable<Boolean> cir) {
        if (copies > eaep$batch.selectedLimit(inputs, copies, copies)) cir.setReturnValue(false);
    }
}
