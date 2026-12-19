package com.extendedae_plus.mixin;

import ae2.api.networking.IGrid;
import ae2.container.me.patternencode.PatternProviderUploadService;
import ae2.helpers.patternprovider.PatternContainer;
import com.extendedae_plus.upload.UploadRouting;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PatternProviderUploadService.class, remap = false)
public abstract class UploadRoutingMixin {
    @Inject(method = "processingTargets", at = @At("RETURN"))
    private static void eaep$aliases(IGrid grid, World world, String category,
                                     CallbackInfoReturnable<ObjectArrayList<PatternContainer>> cir) {
        UploadRouting.preferAlias(cir.getReturnValue(), grid, world, category);
    }
}
