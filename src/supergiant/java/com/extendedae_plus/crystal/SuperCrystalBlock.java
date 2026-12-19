package com.extendedae_plus.crystal;

import ae2.block.misc.CrystalAssemblerBlock;

public final class SuperCrystalBlock extends CrystalAssemblerBlock {
    @Override
    public net.minecraft.tileentity.TileEntity createTileEntity(net.minecraft.world.World world,
            net.minecraft.block.state.IBlockState state) {
        return new SuperCrystalAssembler();
    }
}
