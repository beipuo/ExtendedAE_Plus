package com.extendedae_plus.menu;

import ae2.tile.AEBaseTile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;

public abstract class DeviceMenu<T extends AEBaseTile> extends Container {
    public final T tile;
    protected final EntityPlayer player;
    private int deviceSlots;
    private NBTTagCompound lastState;
    private NBTTagCompound state = new NBTTagCompound();

    protected DeviceMenu(EntityPlayer player, T tile) {
        this.player = player;
        this.tile = tile;
    }

    protected void bindInventory(int x, int y) {
        deviceSlots = inventorySlots.size();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlotToContainer(new Slot(player.inventory, 9 + 9 * row + column, x + 18 * column, y + 18 * row));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlotToContainer(new Slot(player.inventory, column, x + 18 * column, y + 58));
        }
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= inventorySlots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = getSlot(slotIndex);
        if (!slot.getHasStack() || !slot.canTakeStack(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();
        boolean moved = slotIndex < deviceSlots
                ? mergeItemStack(stack, deviceSlots, inventorySlots.size(), true)
                : moveToDevice(stack);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.putStack(ItemStack.EMPTY);
        } else {
            slot.onSlotChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    protected boolean moveToDevice(ItemStack stack) {
        return mergeItemStack(stack, 0, deviceSlots, false);
    }

    @Override
    public boolean canInteractWith(EntityPlayer user) {
        return user == player && user.world == tile.getWorld() && !tile.isInvalid()
                && user.getDistanceSqToCenter(tile.getPos()) <= 64
                && user.world.getTileEntity(tile.getPos()) == tile
                && user.canPlayerEdit(tile.getPos(), EnumFacing.UP, ItemStack.EMPTY);
    }

    protected abstract void describe(NBTTagCompound data);
    public abstract void apply(int action, NBTTagCompound data);

    public final NBTTagCompound state() {
        return state;
    }

    public final void setState(NBTTagCompound state) {
        this.state = state;
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (player instanceof EntityPlayerMP serverPlayer && !listeners.isEmpty()) {
            NBTTagCompound data = new NBTTagCompound();
            describe(data);
            if (!data.equals(lastState)) {
                lastState = data;
                MenuNetwork.sync(serverPlayer, this, data);
            }
        }
    }
}
