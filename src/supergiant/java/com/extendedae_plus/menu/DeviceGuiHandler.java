package com.extendedae_plus.menu;

import com.extendedae_plus.client.DeviceScreens;
import com.extendedae_plus.cutter.CutterMenu;
import com.extendedae_plus.cutter.CutterTile;
import com.extendedae_plus.provider.ControllerMenu;
import com.extendedae_plus.provider.ControllerTile;
import com.extendedae_plus.storage.TagInterfaceMenu;
import com.extendedae_plus.storage.TagInterfaceTile;
import com.extendedae_plus.wireless.RadioMenu;
import com.extendedae_plus.wireless.RadioTile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public final class DeviceGuiHandler implements IGuiHandler {
    @Override
    public DeviceMenu<?> getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!world.isBlockLoaded(pos)) {
            return null;
        }
        var tile = world.getTileEntity(pos);
        if (tile instanceof ControllerTile controller) {
            return new ControllerMenu(player, controller);
        }
        if (tile instanceof RadioTile radio && radio.isLabeled()) {
            return new RadioMenu(player, radio);
        }
        if (tile instanceof com.extendedae_plus.matrix.MatrixTile matrix) {
            return new com.extendedae_plus.matrix.MatrixMenu(player, matrix);
        }
        if (tile instanceof CutterTile cutter) {
            return new CutterMenu(player, cutter);
        }
        if (tile instanceof TagInterfaceTile tag) {
            return new TagInterfaceMenu(player, tag);
        }
        return null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return DeviceScreens.create(getServerGuiElement(id, player, world, x, y, z));
    }
}
