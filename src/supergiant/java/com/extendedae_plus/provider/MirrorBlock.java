package com.extendedae_plus.provider;

import ae2.api.networking.extensions.GridLogicExtensions;
import ae2.block.AEBaseTileBlock;
import ae2.block.crafting.PushDirection;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import static ae2.block.crafting.PatternProviderBlock.PUSH_DIRECTION;

public final class MirrorBlock extends AEBaseTileBlock<MirrorTile> {
    public MirrorBlock() {
        super(Material.IRON);
        setTileEntity(MirrorTile.class);
        setHardness(2.2F);
        setResistance(11);
        setDefaultState(blockState.getBaseState().withProperty(PUSH_DIRECTION, PushDirection.ALL));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return createBlockState(PUSH_DIRECTION);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(PUSH_DIRECTION).ordinal();
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        var values = PushDirection.values();
        return getDefaultState().withProperty(PUSH_DIRECTION, meta >= 0 && meta < values.length ? values[meta] : PushDirection.ALL);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        super.neighborChanged(state, world, pos, block, from);
        var tile = getTileEntity(world, pos);
        if (tile == null || world.isRemote) return;
        var logic = tile.getLogic();
        logic.invalidateTargetCaches();
        logic.updateRedstoneState();
        var side = GridLogicExtensions.getNeighborSide(pos, from);
        if (side != null) logic.onNeighborChanged(side);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (super.onBlockActivated(world, pos, state, player, hand, side, x, y, z)) return true;
        MirrorTile mirror = getTileEntity(world, pos);
        if (mirror == null) return false;
        if (!world.isRemote) mirror.showStatus(player);
        return true;
    }
}
