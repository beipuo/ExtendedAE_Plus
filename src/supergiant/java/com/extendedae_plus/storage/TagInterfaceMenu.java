package com.extendedae_plus.storage;

import com.extendedae_plus.menu.DeviceMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

public final class TagInterfaceMenu extends DeviceMenu<TagInterfaceTile> {
    public TagInterfaceMenu(EntityPlayer player, TagInterfaceTile tile) {
        super(player, tile);
    }

    @Override
    protected void describe(NBTTagCompound data) {
        data.setString("white", tile.getODFilter(true));
        data.setString("black", tile.getODFilter(false));
    }

    @Override
    public void apply(int action, NBTTagCompound data) {
        if (action == 0 && data.hasKey("white", 8) && data.hasKey("black", 8)) {
            tile.setODFilter(data.getString("white"), true);
            tile.setODFilter(data.getString("black"), false);
        }
    }
}
