package com.extendedae_plus.cutter;

import ae2.api.orientation.IOrientationStrategy;
import ae2.api.orientation.OrientationStrategies;
import com.extendedae_plus.DeviceBlock;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;

public final class CutterBlock extends DeviceBlock<CutterTile> {
    public static final PropertyBool WORKING = PropertyBool.create("working");

    @SuppressWarnings("unchecked")
    public CutterBlock(Class<? extends CutterTile> type) {
        super((Class<CutterTile>) type);
        setFullSize();
        setOpaque();
        setDefaultState(getDefaultState().withProperty(WORKING, false));
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return createBlockState(WORKING);
    }

    @Override
    protected IBlockState updateBlockStateFromTileEntity(IBlockState state, CutterTile tile) {
        return state.withProperty(WORKING, tile.isWorking());
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}
