package com.extendedae_plus.wireless;

import com.extendedae_plus.menu.DeviceMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

public final class RadioMenu extends DeviceMenu<RadioTile> {
    private static final int PAGE_SIZE = 5;
    private int page;

    public RadioMenu(EntityPlayer player, RadioTile tile) {
        super(player, tile);
    }

    @Override
    protected void describe(NBTTagCompound data) {
        data.setBoolean("editable", tile.mayConfigure(player));
        data.setBoolean("linked", tile.linked());
        data.setLong("frequency", tile.frequency());
        data.setBoolean("master", tile.master());
        data.setBoolean("locked", tile.locked());
        data.setString("label", tile.label());
        if (tile.isLabeled() && tile.mayConfigure(player)) {
            var all = Labels.get(tile.getWorld()).names(tile.namespace());
            int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
            page = Math.clamp(page, 0, pages - 1);
            NBTTagList rows = new NBTTagList();
            all.stream().skip((long) page * PAGE_SIZE).limit(PAGE_SIZE).forEach(label -> rows.appendTag(new NBTTagString(label)));
            data.setTag("rows", rows);
            data.setInteger("page", page);
            data.setInteger("pages", pages);
            data.setInteger("online", WirelessService.online(tile.frequency()));
        }
    }

    @Override
    public void apply(int action, NBTTagCompound data) {
        if (!tile.mayConfigure(player)) {
            return;
        }
        if (!tile.isLabeled()) {
            switch (action) {
                case 0 -> tile.tune(data.getLong("frequency"), tile.master());
                case 1 -> tile.tune(tile.frequency(), !tile.master());
                case 2 -> tile.lock(!tile.locked());
            }
            return;
        }
        String label = data.getString("label").trim();
        Labels directory = Labels.get(tile.getWorld());
        switch (action) {
            case 0 -> {
                long id = directory.create(tile.namespace(), label);
                if (id > 0) {
                    tile.setLabel(label, id);
                }
            }
            case 1 -> tile.setLabel("", 0);
            case 2 -> {
                if (Labels.valid(label)) {
                    directory.delete(tile.namespace(), label);
                    WirelessService.requestRefresh();
                }
            }
            case 3 -> page--;
            case 4 -> page++;
            case 5 -> {
                long id = directory.resolve(tile.namespace(), label);
                if (id > 0) {
                    tile.setLabel(label, id);
                }
            }
        }
    }
}
