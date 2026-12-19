package com.extendedae_plus.mixin;

import ae2.api.networking.IGrid;
import ae2.container.me.patternencode.ContainerPatternEncodingTerm;
import ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadPreparation;
import ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadResult;
import ae2.container.slot.RestrictedInputSlot;
import ae2.helpers.patternprovider.PatternInventory.Transfer;
import com.extendedae_plus.upload.UploadPreferences;
import com.extendedae_plus.upload.UploadRouting;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ContainerPatternEncodingTerm.class, remap = false)
public abstract class EncodingMixin implements com.extendedae_plus.upload.UploadUndo {

    @Inject(method = "tryCommitUpload", at = @At("RETURN"))
    private void eaep$recordUpload(ProcessingPatternUploadPreparation preparation, ItemStack pattern,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ProcessingPatternUploadResult> result) {
        if (result.getReturnValue() != ProcessingPatternUploadResult.SUCCESS) return;
        var menu = (ContainerPatternEncodingTerm) (Object) this;
        com.extendedae_plus.upload.UploadUndo.remember(menu.getPlayer(), preparation);
    }

    @Override
    public void eaep$undoUpload() {
        var menu = (ContainerPatternEncodingTerm) (Object) this;
        var player = menu.getPlayer();
        var receipt = com.extendedae_plus.upload.UploadUndo.receipt(player);
        var grid = getProviderSelectionGrid();
        if (receipt == null || grid == null
                || !grid.getService(ae2.me.service.ActivePatternProviderDirectory.class)
                        .isActiveProvider(receipt.container())
                || receipt.container().isReadOnly()
                || receipt.container().getTerminalPatternInventory() != receipt.inventory()
                || receipt.slot() >= receipt.inventory().size()
                || !ItemStack.areItemStacksEqual(receipt.pattern(), receipt.inventory().getStackInSlot(receipt.slot()))) {
            player.sendStatusMessage(new TextComponentTranslation("eaep.upload.undo_unavailable"), true);
            return;
        }
        com.extendedae_plus.upload.UploadUndo.clear(player);
        ItemStack returned = receipt.inventory().extractItem(receipt.slot(), 1, false);
        if (returned.isEmpty()) {
            player.sendStatusMessage(new TextComponentTranslation("eaep.upload.undo_unavailable"), true);
            return;
        }
        net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(player, returned);
        player.sendStatusMessage(new TextComponentTranslation("eaep.upload.undone"), true);
    }
    @Shadow @Final private RestrictedInputSlot encodedPatternSlot;
    @Shadow protected abstract IGrid getProviderSelectionGrid();
    @Shadow private ProcessingPatternUploadResult tryCommitUpload(ProcessingPatternUploadPreparation target, ItemStack pattern) {
        throw new AssertionError();
    }

    @Inject(method = "encode(Z)V", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lae2/container/me/patternencode/ContainerPatternEncodingTerm;insertEncodedPatternIntoOutputSlot(Lnet/minecraft/item/ItemStack;)V"))
    private void eaep$afterEncoding(boolean shift, CallbackInfo ci) {
        if (shift) return;
        var menu = (ContainerPatternEncodingTerm) (Object) this;
        var grid = getProviderSelectionGrid();
        if (menu.isClientSide() || grid == null) return;
        var player = menu.getPlayer();
        var pattern = encodedPatternSlot.getStack().copy();
        var transfer = Transfer.decode(pattern, player.world, grid);
        if (transfer == null || grid.getCraftingService().isKnownPattern(transfer.key())) return;
        var target = UploadRouting.uniqueTarget(grid, player.world, transfer, ((UploadPreferences.Menu) menu).eaep$auto());
        if (target == null) return;
        var slot = UploadSlotAccess.eaep$findSlot(target, transfer);
        if (slot == null || !ItemStack.areItemStacksEqual(pattern, encodedPatternSlot.getStack()) || grid != getProviderSelectionGrid()) return;
        if (tryCommitUpload(slot, pattern) == ProcessingPatternUploadResult.SUCCESS) {
            player.sendStatusMessage(new TextComponentTranslation("eaep.upload.sent", target.getTerminalGroup().name()), true);
        }
    }
}
