package com.extendedae_plus.storage;

import ae2.api.config.Actionable;
import ae2.api.config.IncludeExclude;
import ae2.api.networking.security.IActionSource;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKey;
import ae2.api.stacks.KeyCounter;
import ae2.api.storage.MEStorageChangeListener;
import ae2.api.storage.StorageCells;
import ae2.api.storage.cells.CellState;
import ae2.api.storage.cells.ISaveProvider;
import ae2.api.storage.cells.StorageCell;
import ae2.core.AELog;
import ae2.text.TextComponentItemStack;
import ae2.util.CellWorkbenchFilter;
import ae2.util.prioritylist.IPartitionList;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.common.FMLCommonHandler;

import java.lang.ref.WeakReference;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;

final class InfinityInventory implements StorageCell {
    // Another view of a still blank stack may perform the first committed write.
    private static final Map<ItemStack, List<WeakReference<InfinityInventory>>> BLANK_VIEWS = new WeakHashMap<>();
    private final ItemStack stack;
    private final ISaveProvider host;
    private final IncludeExclude mode;
    private final IPartitionList filter;
    private final Map<MEStorageChangeListener, Registration> listeners = new IdentityHashMap<>();
    private InfinityData contents;
    private Registration dispatching;
    private boolean refresh;

    InfinityInventory(ItemStack stack, InfinityCell cell, ISaveProvider host) {
        this.stack = stack;
        this.host = host;
        mode = CellWorkbenchFilter.getMode(CellWorkbenchFilter.isInverted(stack, cell));
        filter = CellWorkbenchFilter.createPartitionList(stack, cell, CellWorkbenchFilter.isFuzzy(stack, cell));
    }

    private static MapStorage storage() {
        if (FMLCommonHandler.instance().getEffectiveSide().isClient()) return null;
        var world = DimensionManager.getWorld(0);
        return world == null ? null : world.getMapStorage();
    }

    private InfinityData data(boolean create) {
        if (contents != null) return contents;
        var storage = storage();
        if (storage == null) return null;
        var tag = stack.getSubCompound(InfinityCell.DATA);
        UUID id = tag != null && tag.hasUniqueId("id") ? tag.getUniqueId("id") : null;
        if (id == null && !create) return null;
        if (id == null) {
            id = UUID.randomUUID();
            stack.getOrCreateSubCompound(InfinityCell.DATA).setUniqueId("id", id);
        }
        String name = "extendedae_plus_cell_" + id;
        contents = (InfinityData) storage.getOrLoadData(InfinityData.class, name);
        if (contents == null && create) {
            contents = new InfinityData(name);
            storage.setData(name, contents);
        }
        if (contents != null) {
            contents.attach(this);
            var pending = BLANK_VIEWS.remove(stack);
            if (pending != null) {
                for (var ref : pending) {
                    var view = ref.get();
                    if (view == null) continue;
                    view.contents = contents;
                    contents.attach(view);
                }
            }
        }
        return contents;
    }

    private boolean accepts(AEKey key) {
        if (key == null || !filter.matchesFilter(key, mode)) return false;
        if (key instanceof AEItemKey item) {
            if (item.getItem() instanceof InfinityCell) return item.toStack().getSubCompound(InfinityCell.DATA) == null;
            var nested = StorageCells.getCellInventory(item.toStack(), null);
            if (nested != null && (!nested.canFitInsideCell() || nested.getStatus() != CellState.EMPTY)) return false;
        }
        return true;
    }

    @Override
    public long insert(AEKey key, long amount, Actionable action, IActionSource source) {
        if (amount <= 0 || storage() == null || !accepts(key)) return 0;
        if (action == Actionable.MODULATE) {
            var data = data(true);
            if (data == null) return 0;
            data.change(key, amount);
        }
        return amount;
    }

    @Override
    public long extract(AEKey key, long amount, Actionable action, IActionSource source) {
        if (amount <= 0 || key == null) return 0;
        var data = data(false);
        if (data == null) return 0;
        long removed = Math.min(amount, data.visible(key));
        if (removed > 0 && action == Actionable.MODULATE) data.change(key, -removed);
        return removed;
    }

    @Override
    public boolean isPreferredStorageFor(AEKey key, IActionSource source) {
        if (!accepts(key)) return false;
        var data = data(false);
        return !filter.isEmpty() && mode == IncludeExclude.WHITELIST || data != null && data.visible(key) > 0;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        var data = data(false);
        if (data != null) data.enumerate(out);
    }

    @Override
    public CellState getStatus() {
        var data = data(false);
        if (data != null) return data.isEmpty() ? CellState.EMPTY : CellState.NOT_EMPTY;
        var tag = stack.getSubCompound(InfinityCell.DATA);
        return tag == null || tag.getInteger("types") == 0 ? CellState.EMPTY : CellState.NOT_EMPTY;
    }

    @Override
    public double getIdleDrain() { return 512; }

    @Override
    public boolean canFitInsideCell() { return getStatus() == CellState.EMPTY; }

    @Override
    public ITextComponent getDescription() { return TextComponentItemStack.of(stack); }

    @Override
    public void persist() {
        if (contents != null) contents.describe(stack.getOrCreateSubCompound(InfinityCell.DATA));
    }

    @Override
    public void addListener(MEStorageChangeListener listener, Object token) {
        Objects.requireNonNull(listener);
        if (listeners.containsKey(listener)) throw new IllegalStateException("Storage listener already registered");
        if (listeners.isEmpty() && data(false) == null && storage() != null) {
            var views = BLANK_VIEWS.computeIfAbsent(stack, key -> new java.util.ArrayList<>());
            views.removeIf(ref -> ref.get() == null || ref.get() == this);
            views.add(new WeakReference<>(this));
        }
        listeners.put(listener, new Registration(listener, token));
    }

    @Override
    public void removeListener(MEStorageChangeListener listener) {
        listeners.remove(listener);
    }

    void changed(InfinityData source, AEKey key, long delta) {
        if (source != contents || stack.isEmpty()) return;
        persist();
        if (host != null) host.saveChanges();
        if (delta == 0 || listeners.isEmpty()) return;
        if (dispatching != null) {
            listeners.remove(dispatching.listener());
            refresh = true;
            return;
        }
        boolean full = false;
        do {
            refresh = false;
            for (var entry : List.copyOf(listeners.values())) {
                var listener = entry.listener();
                if (listeners.get(listener) != entry) continue;
                dispatching = entry;
                try {
                    if (!listener.isValid(entry.token())) listeners.remove(listener);
                    else if (full) listener.onListUpdate();
                    else listener.onStackChange(key, delta);
                } catch (RuntimeException failure) {
                    listeners.remove(listener);
                    AELog.warn(failure, "Removed a failing infinity cell listener");
                } finally {
                    dispatching = null;
                }
                if (refresh) break;
            }
            full = true;
        } while (refresh && !listeners.isEmpty());
    }

    private record Registration(MEStorageChangeListener listener, Object token) {}
}
