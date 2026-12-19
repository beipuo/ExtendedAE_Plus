package com.extendedae_plus;

import ae2.block.AEBaseTileBlock;
import ae2.tile.AEBaseTile;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class DeviceBlock<T extends AEBaseTile> extends AEBaseTileBlock<T> {
    public static class NonFull<T extends AEBaseTile> extends DeviceBlock<T> {
        private final BlockRenderLayer layer;

        public NonFull(Class<T> tileType, BlockRenderLayer layer) {
            super(tileType);
            this.layer = layer;
            setFullSize();
            setOpaque();
            setLightOpacity(0);
        }

        @Override
        public BlockRenderLayer getRenderLayer() {
            return layer;
        }
    }

    public DeviceBlock(Class<T> tileType) {
        super(Material.IRON);
        setTileEntity(tileType);
        setHardness(2.2F);
        setResistance(11);
        setHarvestLevel("pickaxe", 0);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (super.onBlockActivated(world, pos, state, player, hand, side, x, y, z)) {
            return true;
        }
        T tile = getTileEntity(world, pos);
        if (tile == null || player.isSneaking()) {
            return false;
        }
        if (!world.isRemote && player.canPlayerEdit(pos, side, player.getHeldItem(hand))) {
            player.openGui(ExtendedAEPlus.instance, 0, world, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }
}
