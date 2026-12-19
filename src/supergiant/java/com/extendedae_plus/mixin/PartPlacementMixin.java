package com.extendedae_plus.mixin;

import ae2.api.parts.IPart;
import ae2.api.parts.IPartItem;
import ae2.parts.CableBusContainer;
import com.extendedae_plus.wireless.AutoLinks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;

@Mixin(value = CableBusContainer.class, remap = false)
public abstract class PartPlacementMixin {
    @Inject(method = "addPart", at = @At("RETURN"))
    private void eaep$placed(IPartItem<?> item, EnumFacing side, EntityPlayer player,
                             CallbackInfoReturnable<IPart> result) {
        if (player != null && side != null && result.getReturnValue() != null) {
            AutoLinks.placedPart(player, ((CableBusContainer) (Object) this).getTileEntity(), side, result.getReturnValue());
        }
    }
}
