package com.extendedae_plus;

import ae2.api.orientation.IOrientationStrategy;
import ae2.api.orientation.OrientationStrategies;
import ae2.block.AEBaseBlock;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;

public final class DollBlock extends AEBaseBlock {
    public DollBlock() {
        super(Material.CLOTH);
        setHardness(0.5F);
        setFullSize();
        setOpaque();
        boundingBox = new AxisAlignedBB(0.1875, 0, 0.1875, 0.8125, 0.875, 0.8125);
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}
