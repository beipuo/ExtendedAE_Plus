package com.extendedae_plus.upload;

public interface UploadUndo {
    void eaep$undoUpload();

    static void remember(net.minecraft.entity.player.EntityPlayer player,
                         ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadPreparation preparation) {
        clear(player);
        var target = (com.extendedae_plus.mixin.UploadPreparationAccess) (Object) preparation;
        var inventory = target.eaep$inventory();
        var container = target.eaep$container();
        int slot = target.eaep$slot();
        var pattern = target.eaep$encodedPattern();
        if (container != null && inventory != null && slot >= 0 && slot < inventory.size()
                && net.minecraft.item.ItemStack.areItemStacksEqual(pattern, inventory.getStackInSlot(slot))) {
            Pending.RECEIPTS.put(player, new Receipt(container, inventory, slot, pattern.copy()));
        }
    }

    static Receipt receipt(net.minecraft.entity.player.EntityPlayer player) {
        return Pending.RECEIPTS.get(player);
    }

    static void clear(net.minecraft.entity.player.EntityPlayer player) {
        Pending.RECEIPTS.remove(player);
    }

    final class Pending {
        private static final java.util.Map<net.minecraft.entity.player.EntityPlayer, Receipt> RECEIPTS =
                new java.util.WeakHashMap<>();

        private Pending() {}
    }

    record Receipt(ae2.helpers.patternprovider.PatternContainer container,
                   ae2.api.inventories.InternalInventory inventory, int slot,
                   net.minecraft.item.ItemStack pattern) {}
}
