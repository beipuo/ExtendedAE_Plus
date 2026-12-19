package com.extendedae_plus.storage;

import ae2.api.stacks.AEKey;
import ae2.api.stacks.KeyCounter;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.storage.WorldSavedData;

import java.math.BigInteger;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class InfinityData extends WorldSavedData {
    private static final BigInteger MAX = BigInteger.valueOf(Long.MAX_VALUE);
    private final Map<AEKey, BigInteger> amounts = new HashMap<>();
    private final Set<InfinityInventory> views = Collections.newSetFromMap(new WeakHashMap<>());
    private BigInteger total = BigInteger.ZERO;
    private NBTTagList unavailable = new NBTTagList();

    public InfinityData(String name) {
        super(name);
    }

    void attach(InfinityInventory view) {
        views.add(view);
    }

    boolean isEmpty() {
        return amounts.isEmpty() && unavailable.isEmpty();
    }

    void describe(NBTTagCompound item) {
        item.setInteger("types", amounts.size() + unavailable.tagCount());
        item.setString("total", total.toString());
    }

    long visible(AEKey key) {
        return amounts.getOrDefault(key, BigInteger.ZERO).min(MAX).longValue();
    }

    void enumerate(KeyCounter out) {
        amounts.forEach((key, value) -> {
            long amount = value.min(MAX).longValue();
            if (out.get(key) > Long.MAX_VALUE - amount) out.set(key, Long.MAX_VALUE);
            else out.add(key, amount);
        });
    }

    void change(AEKey key, long amount) {
        BigInteger before = amounts.getOrDefault(key, BigInteger.ZERO);
        BigInteger delta = BigInteger.valueOf(amount);
        BigInteger after = before.add(delta);
        if (after.signum() < 0) throw new IllegalStateException("Invalid infinity cell withdrawal");
        if (after.signum() == 0) amounts.remove(key);
        else amounts.put(key, after);
        total = total.add(delta);
        markDirty();
        long visibleDelta = after.min(MAX).longValue() - before.min(MAX).longValue();
        for (var view : List.copyOf(views)) view.changed(this, key, visibleDelta);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        amounts.clear();
        unavailable = new NBTTagList();
        total = BigInteger.ZERO;
        var list = tag.getTagList("contents", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            var entry = list.getCompoundTagAt(i);
            var bytes = entry.getByteArray("amount");
            if (bytes.length == 0) continue;
            BigInteger amount = new BigInteger(bytes);
            if (amount.signum() <= 0) continue;
            var key = AEKey.fromTagGeneric(entry.getCompoundTag("key"));
            // Keep entries from temporarily absent key types through the next save.
            if (key == null) unavailable.appendTag(entry.copy());
            else amounts.merge(key, amount, BigInteger::add);
            total = total.add(amount);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList contents = unavailable.copy();
        amounts.forEach((key, value) -> {
            var entry = new NBTTagCompound();
            entry.setTag("key", key.toTagGeneric());
            entry.setByteArray("amount", value.toByteArray());
            contents.appendTag(entry);
        });
        tag.setTag("contents", contents);
        return tag;
    }
}
