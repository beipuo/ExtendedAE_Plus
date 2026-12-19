package com.extendedae_plus.wireless;

import com.extendedae_plus.PlusConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class Labels extends WorldSavedData {
    private static final String ID = "extendedae_plus_labels";
    private final Map<String, Map<String, Long>> networks = new TreeMap<>();
    private long nextId = 1_000_000;

    public Labels(String name) {
        super(name);
    }

    static Labels get(World world) {
        var storage = world.getMapStorage();
        var result = (Labels) storage.getOrLoadData(Labels.class, ID);
        if (result == null) {
            result = new Labels(ID);
            storage.setData(ID, result);
        }
        return result;
    }

    static String namespace(World world, String owner) {
        return PlusConfig.wirelessCrossDimEnable ? owner : owner + "/" + world.provider.getDimension();
    }

    static boolean valid(String label) {
        return !label.isEmpty() && label.length() <= 64
                && label.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || c == '_' || c == '-');
    }

    long create(String namespace, String label) {
        if (!valid(label)) {
            return 0;
        }
        Map<String, Long> entries = networks.computeIfAbsent(namespace, key -> new TreeMap<>());
        return entries.computeIfAbsent(label, key -> {
            markDirty();
            return nextId++;
        });
    }

    long resolve(String namespace, String label) {
        return networks.getOrDefault(namespace, Map.of()).getOrDefault(label, 0L);
    }

    void delete(String namespace, String label) {
        Map<String, Long> entries = networks.get(namespace);
        if (entries != null && entries.remove(label) != null) {
            if (entries.isEmpty()) {
                networks.remove(namespace);
            }
            markDirty();
        }
    }

    List<String> names(String namespace) {
        return List.copyOf(networks.getOrDefault(namespace, Map.of()).keySet());
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        networks.clear();
        nextId = Math.max(1_000_000, tag.getLong("nextId"));
        var entries = tag.getTagList("networks", 10);
        for (int i = 0; i < entries.tagCount(); i++) {
            var record = entries.getCompoundTagAt(i);
            networks.computeIfAbsent(record.getString("owner"), key -> new TreeMap<>())
                    .put(record.getString("label"), record.getLong("id"));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList entries = new NBTTagList();
        networks.forEach((owner, group) -> group.forEach((label, id) -> {
            NBTTagCompound record = new NBTTagCompound();
            record.setString("owner", owner);
            record.setString("label", label);
            record.setLong("id", id);
            entries.appendTag(record);
        }));
        tag.setTag("networks", entries);
        tag.setLong("nextId", nextId);
        return tag;
    }
}
