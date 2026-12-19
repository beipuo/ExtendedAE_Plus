package com.extendedae_plus.storage;

import ae2.api.config.FuzzyMode;
import ae2.api.storage.cells.ICellHandler;
import ae2.api.storage.cells.ICellWorkbenchItem;
import ae2.api.storage.cells.ISaveProvider;
import ae2.api.storage.cells.StorageCell;
import ae2.api.upgrades.IUpgradeInventory;
import ae2.api.upgrades.UpgradeInventories;
import ae2.items.contents.CellConfig;
import ae2.util.ConfigInventory;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.List;

public final class InfinityCell extends Item implements ICellWorkbenchItem, ICellHandler {
    static final String DATA = "extendedae_plus";

    public InfinityCell() {
        setMaxStackSize(1);
    }

    @Override
    public boolean isCell(ItemStack stack) {
        return stack.getItem() == this;
    }

    @Override
    public StorageCell getCellInventory(ItemStack stack, ISaveProvider host) {
        return isCell(stack) ? new InfinityInventory(stack, this, host) : null;
    }

    @Override
    public IUpgradeInventory getUpgrades(ItemStack stack) {
        return UpgradeInventories.forItem(stack, 4);
    }

    @Override
    public ConfigInventory getConfigInventory(ItemStack stack) {
        return CellConfig.create(stack);
    }

    @Override
    public FuzzyMode getFuzzyMode(ItemStack stack) {
        var tag = stack.getSubCompound(DATA);
        if (tag != null) {
            for (var mode : FuzzyMode.values()) {
                if (mode.name().equals(tag.getString("fuzzy"))) return mode;
            }
        }
        return FuzzyMode.IGNORE_ALL;
    }

    @Override
    public void setFuzzyMode(ItemStack stack, FuzzyMode mode) {
        stack.getOrCreateSubCompound(DATA).setString("fuzzy", mode.name());
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flags) {
        var tag = stack.getSubCompound(DATA);
        int types = tag == null ? 0 : tag.getInteger("types");
        String amount = tag == null || !tag.hasKey("total") ? "0" : tag.getString("total");
        lines.add(new TextComponentTranslation("eaep.cell.amount", amount).getFormattedText());
        lines.add(new TextComponentTranslation("eaep.cell.types", types).getFormattedText());
        if (flags.isAdvanced() && tag != null && tag.hasUniqueId("id")) lines.add(tag.getUniqueId("id").toString());
    }
}
