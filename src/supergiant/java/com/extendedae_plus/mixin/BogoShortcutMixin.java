package com.extendedae_plus.mixin;

import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.cleanroommc.bogosorter.common.network.CShortcut", remap = false)
public abstract class BogoShortcutMixin {
    @Shadow private int slotNumber;

    // A shortcut can arrive after a menu switch, or point at a client-only ME slot.
    @Inject(method = "executeServer", at = @At("HEAD"), cancellable = true)
    private void eaep$checkSlot(NetHandlerPlayServer handler, CallbackInfoReturnable<Object> cir) {
        var menu = handler.player.openContainer;
        if (menu == null || slotNumber < 0 || slotNumber >= menu.inventorySlots.size()) {
            cir.setReturnValue(null);
        }
    }
}
