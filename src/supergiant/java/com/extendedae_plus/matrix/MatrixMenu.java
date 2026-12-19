package com.extendedae_plus.matrix;

import com.extendedae_plus.menu.DeviceMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

public final class MatrixMenu extends DeviceMenu<MatrixTile> {
    private static final int PAGE_SIZE = 54;
    private int page;

    public MatrixMenu(EntityPlayer player, MatrixTile tile) {
        super(player, tile);
        var slots = new ItemStackHandler(PAGE_SIZE) {
            private int index(int slot) {
                return page * PAGE_SIZE + slot;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                if (player.world.isRemote) return super.getStackInSlot(slot);
                var inventory = tile.getTerminalPatternInventory();
                int index = index(slot);
                return index < inventory.size() ? inventory.getStackInSlot(index) : ItemStack.EMPTY;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (player.world.isRemote) return true;
                var inventory = tile.getTerminalPatternInventory();
                int index = index(slot);
                return index < inventory.size() && inventory.isItemValid(index, stack);
            }

            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                if (player.world.isRemote) {
                    super.setStackInSlot(slot, stack);
                    return;
                }
                var inventory = tile.getTerminalPatternInventory();
                int index = index(slot);
                if (index < inventory.size() && (stack.isEmpty() || inventory.isItemValid(index, stack))) {
                    inventory.setItemDirect(index, stack);
                }
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (player.world.isRemote) return super.extractItem(slot, amount, simulate);
                var inventory = tile.getTerminalPatternInventory();
                int index = index(slot);
                return index < inventory.size() ? inventory.extractItem(index, amount, simulate) : ItemStack.EMPTY;
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (player.world.isRemote) return super.insertItem(slot, stack, simulate);
                var inventory = tile.getTerminalPatternInventory();
                int index = index(slot);
                return index < inventory.size() ? inventory.insertItem(index, stack, simulate) : stack;
            }
        };
        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            addSlotToContainer(new SlotItemHandler(slots, slot, 8 + slot % 9 * 18, 43 + slot / 9 * 18));
        }
        bindInventory(8, 159);
    }

    @Override
    public boolean canInteractWith(EntityPlayer user) {
        return user == player && (user.world.isRemote || tile.canUseMenu(user));
    }

    private int pages() {
        return Math.max(1, (tile.getActivePatternSlots() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    protected void describe(NBTTagCompound data) {
        data.setInteger("page", page + 1);
        data.setInteger("pages", pages());
        data.setInteger("parallel", tile.parallel());
    }

    @Override
    public void apply(int action, NBTTagCompound data) {
        if ((action == 0 || action == 1) && player.inventory.getItemStack().isEmpty()) {
            page = Math.clamp(page + (action == 0 ? -1 : 1), 0, pages() - 1);
        }
    }
}
