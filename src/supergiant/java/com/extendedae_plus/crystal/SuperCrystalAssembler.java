package com.extendedae_plus.crystal;

import ae2.tile.misc.TileCrystalAssembler;
import com.extendedae_plus.Content;
import net.minecraft.item.ItemStack;

public final class SuperCrystalAssembler extends TileCrystalAssembler {
    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.SUPER_CRYSTAL_ASSEMBLER);
    }

    @Override
    public ItemStack getMainContainerIcon() {
        return getItemFromTile();
    }
}
