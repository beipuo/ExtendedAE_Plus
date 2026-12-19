package com.extendedae_plus.wireless;

import com.extendedae_plus.Content;
import com.extendedae_plus.DeviceBlock;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

public final class RadioBlock<T extends RadioTile> extends DeviceBlock<T> {
    public static final PropertyInteger STATE = PropertyInteger.create("state", 0, 5);

    public RadioBlock(Class<T> tileType) {
        super(tileType);
        setDefaultState(getDefaultState().withProperty(STATE, 5));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return createBlockState(STATE);
    }

    @Override
    protected IBlockState updateBlockStateFromTileEntity(IBlockState state, T tile) {
        return state.withProperty(STATE, tile.indicator());
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float x, float y, float z) {
        var tile = getTileEntity(world, pos);
        if (tile == null) {
            return false;
        }
        ItemStack held = player.getHeldItem(hand);
        if (!tile.isLabeled() && (held.getItem() == Content.CHANNEL_CARD || player.isSneaking())) {
            if (!world.isRemote && tile.mayConfigure(player) && player.canPlayerEdit(pos, side, held)) {
                if (held.getItem() == Content.CHANNEL_CARD) {
                    if (player.isSneaking()) {
                        tile.tune(ChannelCard.frequency(held), tile.master());
                    } else {
                        ChannelCard.set(held, tile.frequency(), player);
                    }
                } else {
                    int step = held.getItem() == Item.getItemFromBlock(Blocks.REDSTONE_TORCH) ? 10 : 1;
                    if (held.getItem() == Items.STICK) {
                        step = -10;
                    }
                    if (tile.frequency() <= Long.MAX_VALUE - Math.max(0, step)) {
                        tile.tune(tile.frequency() + step, tile.master());
                    }
                }
                player.sendStatusMessage(new TextComponentTranslation("gui.extendedae_plus.frequency", tile.frequency()), true);
            }
            return true;
        }
        return super.onBlockActivated(world, pos, state, player, hand, side, x, y, z);
    }
}
