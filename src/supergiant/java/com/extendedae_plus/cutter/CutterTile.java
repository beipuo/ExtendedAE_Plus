package com.extendedae_plus.cutter;

import ae2.api.AECapabilities;
import ae2.api.config.Actionable;
import ae2.api.crafting.IPatternDetails;
import ae2.api.implementations.blockentities.ICraftingMachine;
import ae2.api.implementations.blockentities.IPatternProviderBatchTarget;
import ae2.api.implementations.blockentities.PatternContainerGroup;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.KeyCounter;
import ae2.text.TextComponentItemStack;
import net.minecraftforge.common.capabilities.Capability;
import ae2.api.config.PowerMultiplier;
import ae2.api.config.Settings;
import ae2.api.config.YesNo;
import ae2.api.util.IConfigurableObject;
import ae2.util.ConfigManager;
import ae2.api.inventories.InternalInventory;
import ae2.api.networking.IGridNode;
import ae2.api.networking.energy.IEnergySource;
import ae2.api.networking.ticking.IGridTickable;
import ae2.api.networking.ticking.TickRateModulation;
import ae2.api.networking.ticking.TickingRequest;
import ae2.api.orientation.BlockOrientation;
import ae2.api.upgrades.IUpgradeInventory;
import ae2.api.upgrades.IUpgradeableObject;
import ae2.api.upgrades.UpgradeInventories;
import ae2.core.definitions.AEItems;
import ae2.tile.grid.AENetworkedPoweredTile;
import ae2.util.SettingsFrom;
import ae2.util.inv.AppEngInternalInventory;
import ae2.util.inv.CombinedInternalInventory;
import ae2.util.inv.FilteredInternalInventory;
import ae2.util.inv.filter.IAEItemFilter;
import com.extendedae_plus.Content;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.EnumSet;
import java.util.List;

public class CutterTile extends AENetworkedPoweredTile implements IGridTickable, IUpgradeableObject, IConfigurableObject,
        ae2.helpers.IOutputSideConfigHost, ICraftingMachine, IPatternProviderBatchTarget {
    static final int DURATION = 200;
    private final AppEngInternalInventory input = new AppEngInternalInventory(this, 1, 64);
    private final AppEngInternalInventory output = new AppEngInternalInventory(this, 1, 64);
    private final InternalInventory contents = new CombinedInternalInventory(input, output);
    private final InternalInventory automation = new CombinedInternalInventory(
            new FilteredInternalInventory(input, new IAEItemFilter() {
                @Override
                public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
                    return CuttingRecipes.find(stack) != null;
                }

                @Override
                public boolean allowExtract(InternalInventory inventory, int slot, int amount) {
                    return false;
                }
            }), new FilteredInternalInventory(output, new IAEItemFilter() {
                @Override
                public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
                    return false;
                }
            }));
    private final IUpgradeInventory upgrades = UpgradeInventories.forMachine(getItemFromTile().getItem(), 5, this::wake);
    private final ConfigManager config = new ConfigManager(() -> {
        saveChanges();
        wake();
    });
    private int sides = 63;
    private int progress;
    private int batch;
    private ItemStack sample = ItemStack.EMPTY;
    private boolean working;

    public int getProgressPercent() {
        return 100 * progress / DURATION;
    }

    public CutterTile() {
        config.registerSetting(Settings.AUTO_EXPORT, YesNo.NO);
        setInternalMaxPower(20000);
        setPowerSides(getGridConnectableSides(getOrientation()));
        getMainNode().setIdlePowerUsage(0).addService(IGridTickable.class, this);
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing side) {
        return capability == AECapabilities.CRAFTING_MACHINE || capability == AECapabilities.PATTERN_PROVIDER_BATCH_TARGET
                || super.hasCapability(capability, side);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == AECapabilities.CRAFTING_MACHINE) return AECapabilities.CRAFTING_MACHINE.cast(this);
        if (capability == AECapabilities.PATTERN_PROVIDER_BATCH_TARGET) return AECapabilities.PATTERN_PROVIDER_BATCH_TARGET.cast(this);
        return super.getCapability(capability, side);
    }

    @Override
    public PatternContainerGroup getCraftingMachineInfo() {
        var stack = getItemFromTile();
        return new PatternContainerGroup(AEItemKey.of(stack), TextComponentItemStack.of(stack), List.of());
    }

    @Override
    public boolean acceptsPlans() {
        return !isInvalid();
    }

    // The single input slot owns the entire accepted batch. Processing parallelism
    // and output backpressure are handled separately by tickingRequest.
    private ItemStack offeredBatch(IPatternDetails pattern, KeyCounter[] inputs, int copies) {
        if (copies <= 0 || isInvalid() || !pattern.supportsPushInputsToExternalInventory()
                || pattern.getInputs().length != 1
                || inputs.length != 1 || inputs[0].size() != 1 || pattern.getOutputs().size() != 1) return ItemStack.EMPTY;
        var entry = inputs[0].getFirstEntry();
        if (entry == null || !(entry.getKey() instanceof AEItemKey key)) return ItemStack.EMPTY;
        long count = entry.getLongValue();
        if (count <= 0 || count > Math.min(input.getSlotLimit(0), key.getMaxStackSize())
                || count % copies != 0) return ItemStack.EMPTY;
        var slot = pattern.getInputs()[0];
        if (!slot.isValid(key, world) || slot.getMultiplier() <= 0) return ItemStack.EMPTY;
        long perCopy = count / copies;
        if (perCopy % slot.getMultiplier() != 0) return ItemStack.EMPTY;
        boolean validAmount = false;
        for (var variant : slot.possibleInputs()) {
            if (variant.amount() == perCopy / slot.getMultiplier()) {
                validAmount = true;
                break;
            }
        }
        if (!validAmount) return ItemStack.EMPTY;
        var offered = key.toStack((int) count);
        var recipe = CuttingRecipes.find(offered);
        if (recipe == null || count / copies % recipe.amount() != 0) return ItemStack.EMPTY;
        var result = pattern.getPrimaryOutput();
        if (!result.what().equals(AEItemKey.of(recipe.output()))
                || result.amount() != count / copies / recipe.amount() * recipe.output().getCount()) return ItemStack.EMPTY;
        return offered;
    }

    @Override
    public int getMaxPatternPushMultiplier(IPatternDetails pattern, KeyCounter[] inputs, int limit, EnumFacing side) {
        if (limit <= 0) return 0;
        var unit = offeredBatch(pattern, inputs, 1);
        if (unit.isEmpty()) return 0;
        var stored = input.getStackInSlot(0);
        if (!stored.isEmpty() && !ItemHandlerHelper.canItemStacksStack(stored, unit)) return 0;
        int room = Math.min(input.getSlotLimit(0), unit.getMaxStackSize()) - stored.getCount();
        return Math.clamp(room / unit.getCount(), 0, limit);
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, int copies, EnumFacing side) {
        var total = offeredBatch(pattern, inputs, copies);
        if (total.isEmpty()) return false;
        var stored = input.getStackInSlot(0);
        if (!stored.isEmpty() && !ItemHandlerHelper.canItemStacksStack(stored, total)) return false;
        if (!input.insertItem(0, total, true).isEmpty()) return false;
        // Recheck the full delivery before one write. Never return false after
        // inserting a partial stack: the CPU would reclaim the entire batch.
        input.insertItem(0, total, false);
        return true;
    }

    private int getParallelLimit() {
        return switch (upgrades.getInstalledUpgrades(AEItems.PARALLEL_CARD.item())) {
            case 1 -> 4;
            case 2 -> 16;
            case 3 -> 64;
            default -> 1;
        };
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.CUTTER);
    }

    @Override
    public EnumSet<EnumFacing> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.complementOf(EnumSet.of(EnumFacing.UP));
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    @Override
    public InternalInventory getInternalInventory() {
        return contents;
    }

    @Override
    protected InternalInventory getExposedInventoryForSide(EnumFacing side) {
        return automation;
    }

    @Override
    public IItemHandler getExposedItemHandler(EnumFacing side) {
        return automation.toItemHandler();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
        wake();
    }

    private void wake() {
        saveChanges();
        getMainNode().ifPresent((grid, node) -> grid.getTickManager().wakeDevice(node));
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 20, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int elapsed) {
        if (canConfigureOutputSides() && !output.getStackInSlot(0).isEmpty()) {
            exportOutput();
        }
        ItemStack source = input.getStackInSlot(0);
        var recipe = CuttingRecipes.find(source);
        int possible = recipe == null ? 0 : recipe.parallelism(source, output.getStackInSlot(0), getParallelLimit());
        // A partially paid batch must never grow when more ingredients arrive.
        if (batch > possible || !ItemHandlerHelper.canItemStacksStack(source, sample)) {
            progress = 0;
            batch = 0;
        }
        if (possible == 0) {
            setWorking(false);
            return canConfigureOutputSides() && !output.getStackInSlot(0).isEmpty() ? TickRateModulation.SLOWER : TickRateModulation.SLEEP;
        }
        if (batch == 0) {
            batch = possible;
            sample = source.copy();
        }
        int speed = switch (upgrades.getInstalledUpgrades(AEItems.SPEED_CARD.item())) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 10;
            case 4 -> 50;
            default -> 2;
        };
        int advance = Math.min(speed, DURATION - progress);
        double cost = recipe.energy() * batch * advance / DURATION;
        if (!consumePower(cost)) {
            setWorking(false);
            return TickRateModulation.SLOWER;
        }
        setWorking(true);
        progress += advance;
        if (progress >= DURATION) {
            ItemStack result = recipe.output().copy();
            result.setCount(result.getCount() * batch);
            input.extractItem(0, recipe.amount() * batch, false);
            output.insertItem(0, result, false);
            progress = 0;
            batch = 0;
        }
        saveChanges();
        return TickRateModulation.URGENT;
    }

    private boolean consumePower(double cost) {
        IEnergySource source = this;
        if (extractAEPower(cost, Actionable.SIMULATE, PowerMultiplier.CONFIG) + 0.001 < cost) {
            var grid = getMainNode().getGrid();
            if (grid == null) {
                return false;
            }
            source = grid.getEnergyService();
            if (source.extractAEPower(cost, Actionable.SIMULATE, PowerMultiplier.CONFIG) + 0.001 < cost) {
                return false;
            }
        }
        return source.extractAEPower(cost, Actionable.MODULATE, PowerMultiplier.CONFIG) + 0.001 >= cost;
    }

    private void exportOutput() {
        for (EnumFacing face : EnumFacing.VALUES) {
            var target = pos.offset(face);
            if ((sides & 1 << face.getIndex()) == 0 || !world.isBlockLoaded(target)) {
                continue;
            }
            var neighbor = world.getTileEntity(target);
            if (neighbor == null || neighbor instanceof CutterTile) {
                continue;
            }
            var handler = neighbor.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face.getOpposite());
            if (handler != null) {
                var offered = output.getStackInSlot(0);
                var left = ItemHandlerHelper.insertItemStacked(handler, offered.copy(), false);
                if (left.getCount() < offered.getCount()) {
                    output.setItemDirect(0, left);
                }
                if (left.isEmpty()) {
                    return;
                }
            }
        }
    }

    @Override
    public java.util.EnumSet<EnumFacing> getOutputSides() {
        var enabled = java.util.EnumSet.noneOf(EnumFacing.class);
        for (EnumFacing side : EnumFacing.VALUES) {
            if ((sides & 1 << side.getIndex()) != 0) enabled.add(side);
        }
        return enabled;
    }

    @Override
    public java.util.EnumSet<EnumFacing> getAllowedOutputSides() {
        return java.util.EnumSet.allOf(EnumFacing.class);
    }

    @Override
    public void setOutputSideEnabled(EnumFacing side, boolean enabled) {
        int bit = 1 << side.getIndex();
        sides = enabled ? sides | bit : sides & ~bit;
        saveChanges();
        wake();
    }

    @Override
    public ae2.api.orientation.BlockOrientation getBlockOrientation() {
        return getOrientation();
    }

    @Override
    public void returnToMainContainer(EntityPlayer player, ae2.container.ISubGui subGui) {
        player.openGui(com.extendedae_plus.ExtendedAEPlus.instance, 0, world, pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public ItemStack getMainContainerIcon() {
        return getItemFromTile();
    }

    @Override
    public ConfigManager getConfigManager() {
        return config;
    }

    @Override
    public boolean canConfigureOutputSides() {
        return config.getSetting(Settings.AUTO_EXPORT) == YesNo.YES;
    }

    int processingTicks() {
        return progress;
    }

    void describe(NBTTagCompound tag) {
        tag.setBoolean("auto", canConfigureOutputSides());
        tag.setInteger("sides", sides);
        tag.setInteger("progress", progress);
        tag.setInteger("parallel", batch);
    }

    boolean isWorking() {
        return working;
    }

    private void setWorking(boolean active) {
        if (active != working) {
            working = active;
            markForUpdate();
        }
    }

    @Override
    protected void writeToStream(ByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(working);
    }

    @Override
    protected boolean readFromStream(ByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean old = working;
        working = data.readBoolean();
        return changed || old != working;
    }

    @Override
    public void addAdditionalDrops(List<ItemStack> drops) {
        super.addAdditionalDrops(drops);
        for (ItemStack card : upgrades) {
            if (!card.isEmpty()) {
                drops.add(card.copy());
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        upgrades.clear();
    }

    @Override
    public void saveAdditional(NBTTagCompound tag) {
        super.saveAdditional(tag);
        input.writeToNBT(tag, "cutInput");
        output.writeToNBT(tag, "cutOutput");
        upgrades.writeToNBT(tag, "upgrades");
        describe(tag);
        if (batch > 0) {
            tag.setTag("batchInput", sample.writeToNBT(new NBTTagCompound()));
        }
    }

    @Override
    public void loadTag(NBTTagCompound tag) {
        super.loadTag(tag);
        input.readFromNBT(tag, "cutInput");
        output.readFromNBT(tag, "cutOutput");
        upgrades.readFromNBT(tag, "upgrades");
        config.putSetting(Settings.AUTO_EXPORT, tag.getBoolean("auto") ? YesNo.YES : YesNo.NO);
        sides = tag.hasKey("sides") ? tag.getInteger("sides") & 63 : 63;
        progress = Math.clamp(tag.getInteger("progress"), 0, DURATION - 1);
        batch = Math.clamp(tag.getInteger("parallel"), 0, getParallelLimit());
        sample = new ItemStack(tag.getCompoundTag("batchInput"));
    }

    @Override
    public void exportSettings(SettingsFrom mode, NBTTagCompound tag) {
        super.exportSettings(mode, tag);
        if (mode == SettingsFrom.MEMORY_CARD) {
            tag.setBoolean("auto", canConfigureOutputSides());
            tag.setInteger("sides", sides);
        }
    }

    @Override
    public void importSettings(SettingsFrom mode, NBTTagCompound tag, EntityPlayer player) {
        super.importSettings(mode, tag, player);
        if (mode == SettingsFrom.MEMORY_CARD && tag.hasKey("sides")) {
            config.putSetting(Settings.AUTO_EXPORT, tag.getBoolean("auto") ? YesNo.YES : YesNo.NO);
            sides = tag.getInteger("sides") & 63;
            wake();
        }
    }
}
