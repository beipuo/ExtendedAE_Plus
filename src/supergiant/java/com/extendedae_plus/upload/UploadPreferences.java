package com.extendedae_plus.upload;

import com.extendedae_plus.PlusConfig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import java.util.LinkedHashSet;
import java.util.Set;

public final class UploadPreferences {
    public static final int PIN = 0, GROUP = 1, AUTO = 2;
    private static final String TAG = "extendedae_plus:upload";
    private final Set<String> pinned = new LinkedHashSet<>();
    private boolean grouped = true;
    private boolean auto = PlusConfig.uniqueProviderAutoUploadEnable;

    public interface Menu {
        boolean eaep$grouped();
        boolean eaep$auto();
        void eaep$change(int action, NBTTagCompound data);
    }

    public interface Directory {
        UploadPreferences eaep$preferences();
        void eaep$change(int action, NBTTagCompound data);
    }

    public UploadPreferences(EntityPlayer player) {
        var persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        var tag = persisted.getCompoundTag(TAG);
        if (tag.hasKey("grouped")) grouped = tag.getBoolean("grouped");
        if (tag.hasKey("auto")) auto = tag.getBoolean("auto");
        var names = tag.getTagList("pinned", 8);
        for (int i = 0; i < names.tagCount(); i++) pinned.add(names.getStringTagAt(i));
    }

    public boolean grouped() { return grouped; }
    public boolean auto() { return auto; }
    public boolean pinned(String name) { return pinned.contains(name); }

    public void change(EntityPlayer player, int action, String name) {
        switch (action) {
            case GROUP -> grouped = !grouped;
            case AUTO -> auto = !auto;
            case PIN -> {
                if (name == null || name.isEmpty() || name.length() > 256) return;
                if (!pinned.remove(name) && pinned.size() < 512) pinned.add(name);
            }
            default -> { return; }
        }
        var root = player.getEntityData();
        var persisted = root.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        var tag = new NBTTagCompound();
        tag.setBoolean("grouped", grouped);
        tag.setBoolean("auto", auto);
        var names = new NBTTagList();
        for (String pin : pinned) names.appendTag(new NBTTagString(pin));
        tag.setTag("pinned", names);
        persisted.setTag(TAG, tag);
        root.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }
}
