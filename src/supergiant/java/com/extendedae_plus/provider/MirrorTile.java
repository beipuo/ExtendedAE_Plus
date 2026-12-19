package com.extendedae_plus.provider;

import ae2.api.AECapabilities;
import ae2.api.inventories.InternalInventory;
import ae2.api.inventories.VersionedInternalInventory;
import ae2.api.networking.IGridNodeListener;
import ae2.api.orientation.BlockOrientation;
import ae2.api.stacks.AEItemKey;
import ae2.block.crafting.PushDirection;
import ae2.core.AEConfig;
import ae2.core.definitions.AEBlocks;
import ae2.core.gui.locator.GuiHostLocator;
import ae2.helpers.patternprovider.PatternProviderCapacity;
import ae2.helpers.patternprovider.PatternProviderLogic;
import ae2.helpers.patternprovider.PatternProviderLogicHost;
import ae2.me.service.CraftingService;
import ae2.tile.ServerTickingTile;
import ae2.tile.grid.AENetworkedTile;
import ae2.util.SettingsFrom;
import ae2.util.inv.AppEngInternalInventory;
import com.extendedae_plus.Content;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.capabilities.Capability;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static ae2.block.crafting.PatternProviderBlock.PUSH_DIRECTION;

public final class MirrorTile extends AENetworkedTile implements PatternProviderLogicHost, ServerTickingTile {
    private final MirrorLogic logic = new MirrorLogic(this);
    private final Map<String, String> defaults = logic.getConfigManager().exportSettings();
    private MasterLocation master;
    private int retry;
    private WeakReference<InternalInventory> source = new WeakReference<>(null);
    private long revision;

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.MIRROR);
    }

    @Override
    public ItemStack getMainContainerIcon() {
        return getItemFromTile();
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(getItemFromTile());
    }

    @Override
    public PatternProviderLogic getLogic() {
        return logic;
    }

    @Override
    public boolean isReadOnly() { return true; }

    @Override
    public boolean isVisibleInTerminal() { return false; }

    @Override
    public boolean canEditTerminalName() { return false; }

    @Override
    public boolean canModifyTerminalVisibility() { return false; }

    @Override
    public void openGui(EntityPlayer player, GuiHostLocator locator, boolean returning) {
        showStatus(player);
    }

    @Override
    public void exportSettings(SettingsFrom from, NBTTagCompound data) {}

    @Override
    public void importSettings(SettingsFrom from, NBTTagCompound data, EntityPlayer player) {}

    void showStatus(EntityPlayer player) {
        player.sendStatusMessage(master == null ? new TextComponentTranslation("eaep.mirror.unbound")
                : new TextComponentTranslation("eaep.mirror.bound", master.description()), true);
    }

    boolean bound() { return master != null; }

    boolean bind(MasterLocation location) {
        var host = location.resolve(location.loadedWorld());
        if (host == null) return false;
        master = location;
        sync(host);
        saveChanges();
        return true;
    }

    void unbind() {
        master = null;
        source.clear();
        logic.copyFrom(InternalInventory.empty());
        setCustomName(null);
        setPriority(0);
        getConfigManager().importSettings(defaults);
        BatchSettings.defaults().apply(logic);
        setDirection(PushDirection.ALL);
        saveChanges();
    }

    @Override
    public void serverTick() {
        if (master == null || --retry > 0) return;
        var level = master.loadedWorld();
        if (level == null) {
            if (source.get() != null || logic.getActivePatternSlots() > 0) {
                source.clear();
                logic.copyFrom(InternalInventory.empty());
            }
            retry = 40;
            return;
        }
        var host = master.resolve(level);
        if (host == null) unbind();
        else sync(host);
    }

    private void sync(PatternProviderLogicHost host) {
        if (!Objects.equals(getCustomName(), host.getCustomName())) setCustomName(host.getCustomName());
        setPriority(host.getPriority());
        var settings = host.getConfigManager().exportSettings();
        if (!settings.equals(getConfigManager().exportSettings())) getConfigManager().importSettings(settings);
        BatchSettings.get(host.getLogic()).apply(logic);
        var faces = host.getTargets();
        setDirection(faces.size() == 1 ? PushDirection.fromDirection(faces.iterator().next()) : PushDirection.ALL);
        var inventory = host.getLogic().getTerminalPatternInv();
        retry = 20;
        if (inventory instanceof VersionedInternalInventory versioned) {
            long current = versioned.getContentsVersion();
            if (inventory == source.get() && current == revision) return;
            revision = current;
            source = new WeakReference<>(inventory);
            retry = 2;
        }
        logic.copyFrom(inventory);
    }

    private void setDirection(PushDirection direction) {
        var state = getBlockState();
        if (state != null && state.getBlock() == Content.MIRROR && state.getValue(PUSH_DIRECTION) != direction) {
            world.setBlockState(pos, state.withProperty(PUSH_DIRECTION, direction), 3);
            logic.invalidateTargetCaches();
            onGridConnectableSidesChanged();
        }
    }

    private EnumFacing direction() {
        var state = getBlockState();
        if (state == null || state.getBlock() != Content.MIRROR) return null;
        return state.getValue(PUSH_DIRECTION).getDirection();
    }

    @Override
    public EnumSet<EnumFacing> getTargets() {
        EnumFacing side = direction();
        return side == null ? EnumSet.allOf(EnumFacing.class) : EnumSet.of(side);
    }

    @Override
    public EnumSet<EnumFacing> getGridConnectableSides(BlockOrientation orientation) {
        var sides = EnumSet.allOf(EnumFacing.class);
        sides.remove(direction());
        return sides;
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        logic.onMainNodeStateChanged();
    }

    @Override
    public void saveAdditional(NBTTagCompound data) {
        super.saveAdditional(data);
        if (master != null) master.write(data, "master");
        logic.writeToNBT(data);
        data.removeTag(PatternProviderLogic.NBT_PATTERNS);
    }

    @Override
    public void loadTag(NBTTagCompound data) {
        super.loadTag(data);
        master = MasterLocation.read(data, "master");
        source.clear();
        retry = 0;
        logic.readFromNBT(data);
    }

    @Override
    public void addAdditionalDrops(List<ItemStack> drops) {
        logic.addDrops(drops);
    }

    @Override
    public void clearContent() {
        logic.clearContent();
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == AECapabilities.GENERIC_INTERNAL_INV || super.hasCapability(capability, facing);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        return capability == AECapabilities.GENERIC_INTERNAL_INV
                ? AECapabilities.GENERIC_INTERNAL_INV.cast(logic.getReturnInv()) : super.getCapability(capability, facing);
    }

    private static final class MirrorLogic extends PatternProviderLogic {
        private final AppEngInternalInventory hidden = new AppEngInternalInventory(0);
        private int slots;

        MirrorLogic(MirrorTile tile) {
            super(tile.getMainNode(), tile, AEBlocks.PATTERN_PROVIDER.item(),
                    PatternProviderCapacity.getMaxPatternSlots(AEConfig.instance().getPatternProviderExpansionCardLimit()));
        }

        @Override
        public int getActivePatternSlots() { return slots; }

        @Override
        public AppEngInternalInventory getPatternInv() { return hidden; }

        @Override
        public InternalInventory getTerminalPatternInv() { return InternalInventory.empty(); }

        @Override
        public void exportSettings(NBTTagCompound data) {}

        @Override
        public void importSettings(NBTTagCompound data, EntityPlayer player) {}

        void copyFrom(InternalInventory inventory) {
            if (getGrid() != null && getGrid().getCraftingService() instanceof CraftingService service) {
                service.batchPatternChanges(() -> {
                    replace(inventory);
                    return null;
                });
            } else replace(inventory);
        }

        private void replace(InternalInventory inventory) {
            var target = super.getPatternInv();
            int previous = slots;
            slots = Math.min(inventory.size(), target.size());
            for (int i = 0; i < Math.max(previous, slots); i++) {
                ItemStack pattern = i < slots ? inventory.getStackInSlot(i) : ItemStack.EMPTY;
                if (!ItemStack.areItemStacksEqual(pattern, target.getStackInSlot(i))) {
                    target.setItemDirect(i, pattern.copy());
                }
            }
            if (previous != slots) updatePatterns();
        }

        @Override
        public void addDrops(List<ItemStack> drops) {
            // AE2S writes the pattern slots first, followed by actual pending sends and returns.
            int virtual = 0;
            for (ItemStack stack : super.getPatternInv()) if (!stack.isEmpty()) virtual++;
            var all = new ArrayList<ItemStack>();
            super.addDrops(all);
            drops.addAll(all.subList(virtual, all.size()));
        }
    }
}
