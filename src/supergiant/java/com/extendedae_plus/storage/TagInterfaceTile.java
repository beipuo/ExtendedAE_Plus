package com.extendedae_plus.storage;

import ae2.api.config.Actionable;
import ae2.api.networking.GridFlags;
import ae2.api.networking.IGrid;
import ae2.api.networking.security.IActionSource;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKey;
import ae2.api.storage.StorageHelper;
import ae2.parts.automation.special.ODFilterHost;
import ae2.tile.grid.AENetworkedTile;
import ae2.util.SettingsFrom;
import com.extendedae_plus.Content;
import com.extendedae_plus.mixin.OreFilterAccess;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class TagInterfaceTile extends AENetworkedTile implements ODFilterHost {
    public static final int MAX_LENGTH = 1024;
    private final Handler handler = new Handler();
    private String white = "";
    private String black = "";
    private Predicate<AEKey> filter;
    private final List<AEItemKey> slots = new ArrayList<>();
    private long snapshotTick = Long.MIN_VALUE;
    private IGrid snapshotGrid;
    private boolean reading;

    public TagInterfaceTile() {
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(1);
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.TAG_INTERFACE);
    }

    @Override
    public String getODFilter(boolean whitelist) {
        return whitelist ? white : black;
    }

    @Override
    public void setODFilter(String expression, boolean whitelist) {
        if (expression.length() > MAX_LENGTH || expression.equals(getODFilter(whitelist))) {
            return;
        }
        if (whitelist) {
            white = expression.trim();
        } else {
            black = expression.trim();
        }
        filter = null;
        snapshotTick = Long.MIN_VALUE;
        saveChanges();
    }

    private Predicate<AEKey> createFilter() {
        if (white.isBlank() && black.isBlank()) {
            return key -> false;
        }
        Predicate<AEKey> include = white.isBlank() ? key -> true : OreFilterAccess.compile(white, true);
        return black.isBlank() ? include : include.and(OreFilterAccess.compile(black, false));
    }

    private IGrid activeGrid() {
        var node = getGridNode();
        return node != null && node.isActive() && !reading ? node.grid() : null;
    }

    private void refresh(IGrid grid) {
        long tick = world.getTotalWorldTime();
        if (snapshotTick == tick && snapshotGrid == grid) {
            return;
        }
        reading = true;
        try {
            slots.clear();
            if (filter == null) {
                filter = createFilter();
            }
            if (!white.isEmpty() || !black.isEmpty()) {
                for (var entry : grid.getStorageService().getCachedInventory()) {
                    if (entry.getLongValue() > 0 && entry.getKey() instanceof AEItemKey item && filter.test(item)) {
                        slots.add(item);
                    }
                }
            }
            snapshotTick = tick;
            snapshotGrid = grid;
        } finally {
            reading = false;
        }
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing side) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, side);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(handler);
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void saveAdditional(NBTTagCompound data) {
        super.saveAdditional(data);
        exportODFilterMemoryCardSettings(data);
    }

    @Override
    public void loadTag(NBTTagCompound data) {
        super.loadTag(data);
        white = data.getString(MEMORY_CARD_OD_WHITE);
        black = data.getString(MEMORY_CARD_OD_BLACK);
        filter = null;
        snapshotTick = Long.MIN_VALUE;
    }

    @Override
    public void exportSettings(SettingsFrom mode, NBTTagCompound data) {
        super.exportSettings(mode, data);
        exportODFilterMemoryCardSettings(data);
    }

    @Override
    public void importSettings(SettingsFrom mode, NBTTagCompound data, EntityPlayer player) {
        super.importSettings(mode, data, player);
        importODFilterMemoryCardSettings(data);
    }

    private final class Handler implements IItemHandler {
        @Override
        public int getSlots() {
            IGrid grid = activeGrid();
            if (grid == null) {
                return 0;
            }
            refresh(grid);
            return slots.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return extractItem(slot, Integer.MAX_VALUE, true);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            IGrid grid = activeGrid();
            if (grid == null || amount <= 0 || slot < 0) {
                return ItemStack.EMPTY;
            }
            refresh(grid);
            if (slot >= slots.size()) {
                return ItemStack.EMPTY;
            }
            AEItemKey item = slots.get(slot);
            reading = true;
            try {
                long removed = StorageHelper.poweredExtraction(grid.getEnergyService(),
                        grid.getStorageService().getInventory(), item, Math.min(amount, item.getMaxStackSize()),
                        IActionSource.ofMachine(TagInterfaceTile.this), simulate ? Actionable.SIMULATE : Actionable.MODULATE);
                return removed == 0 ? ItemStack.EMPTY : item.toStack((int) removed);
            } finally {
                reading = false;
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < getSlots() ? slots.get(slot).getMaxStackSize() : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
