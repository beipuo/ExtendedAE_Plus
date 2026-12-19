package com.extendedae_plus.cutter;

import ae2.core.definitions.AEItems;
import com.extendedae_plus.menu.DeviceMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.items.SlotItemHandler;

public final class CutterMenu extends DeviceMenu<CutterTile> {
    public final int upgradeSlots;

    public CutterMenu(EntityPlayer player, CutterTile tile) {
        super(player, tile);
        var inventory = tile.getInternalInventory().toItemHandler();
        addSlotToContainer(new SlotItemHandler(inventory, 0, 46, 37) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return CuttingRecipes.find(stack) != null;
            }
        });
        addSlotToContainer(new SlotItemHandler(inventory, 1, 109, 37) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return false;
            }
        });
        var upgrades = tile.getUpgrades().toItemHandler();
        upgradeSlots = upgrades.getSlots();
        int upgradeX = 183;
        int upgradeY = 6;
        for (int slot = 0; slot < upgradeSlots; slot++) {
            addSlotToContainer(new SlotItemHandler(upgrades, slot, upgradeX, upgradeY + 18 * slot));
        }
        bindInventory(8, 100);
    }

    @Override
    protected boolean moveToDevice(ItemStack stack) {
        if (stack.getItem() == AEItems.SPEED_CARD.item()
                || stack.getItem() == AEItems.PARALLEL_CARD.item()) {
            return mergeItemStack(stack, 2, 2 + upgradeSlots, false);
        }
        return CuttingRecipes.find(stack) != null && mergeItemStack(stack, 0, 1, false);
    }

    @Override
    protected void describe(NBTTagCompound data) {
        tile.describe(data);
    }

    @Override
    public void apply(int action, NBTTagCompound data) {
        if (action == 7 && tile.isAutoExportEnabled()) {
            ae2.core.gui.GuiOpener.openGui(player, ae2.container.GuiIds.GuiKey.OUTPUT_SIDES, tile);
        } else if (action == 0) {
            tile.toggleAutoExport();
        }
    }
}
