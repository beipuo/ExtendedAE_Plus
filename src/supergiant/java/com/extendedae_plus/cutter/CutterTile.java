package com.extendedae_plus.cutter;

import ae2.api.config.Actionable;
import ae2.api.config.PowerMultiplier;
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

public class CutterTile extends AENetworkedPoweredTile implements IGridTickable, IUpgradeableObject {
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
    private final IUpgradeInventory upgrades = UpgradeInventories.forMachine(getItemFromTile().getItem(), 4, this::wake);
    private boolean automatic;
    private int sides = 63;
    private int progress;
    private int batch;
    private ItemStack sample = ItemStack.EMPTY;
    private boolean working;

    public CutterTile() {
        setInternalMaxPower(isSuper() ? 64000 : 20000);
        setPowerSides(getGridConnectableSides(getOrientation()));
        getMainNode().setIdlePowerUsage(0).addService(IGridTickable.class, this);
    }

    protected boolean isSuper() {
        return false;
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(isSuper() ? Content.SUPER_CUTTER : Content.CUTTER);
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
        if (automatic && !output.getStackInSlot(0).isEmpty()) {
            exportOutput();
        }
        ItemStack source = input.getStackInSlot(0);
        var recipe = CuttingRecipes.find(source);
        int possible = recipe == null ? 0 : recipe.parallelism(source, output.getStackInSlot(0), isSuper() ? 8 : 1);
        // A partially paid batch must never grow when more ingredients arrive.
        if (batch > possible || !ItemHandlerHelper.canItemStacksStack(source, sample)) {
            progress = 0;
            batch = 0;
        }
        if (possible == 0) {
            setWorking(false);
            return automatic && !output.getStackInSlot(0).isEmpty() ? TickRateModulation.SLOWER : TickRateModulation.SLEEP;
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
        double cost = (isSuper() ? 2000.0 : recipe.energy()) * batch * advance / DURATION;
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

    void changeSetting(int action) {
        if (action == 0) {
            automatic = !automatic;
        } else if (action >= 1 && action <= 6) {
            sides ^= 1 << (action - 1);
        }
        wake();
    }

    void describe(NBTTagCompound tag) {
        tag.setBoolean("auto", automatic);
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
        automatic = tag.getBoolean("auto");
        sides = tag.hasKey("sides") ? tag.getInteger("sides") & 63 : 63;
        progress = Math.clamp(tag.getInteger("progress"), 0, DURATION - 1);
        batch = Math.clamp(tag.getInteger("parallel"), 0, isSuper() ? 8 : 1);
        sample = new ItemStack(tag.getCompoundTag("batchInput"));
    }

    @Override
    public void exportSettings(SettingsFrom mode, NBTTagCompound tag) {
        super.exportSettings(mode, tag);
        if (mode == SettingsFrom.MEMORY_CARD) {
            tag.setBoolean("auto", automatic);
            tag.setInteger("sides", sides);
        }
    }

    @Override
    public void importSettings(SettingsFrom mode, NBTTagCompound tag, EntityPlayer player) {
        super.importSettings(mode, tag, player);
        if (mode == SettingsFrom.MEMORY_CARD && tag.hasKey("sides")) {
            automatic = tag.getBoolean("auto");
            sides = tag.getInteger("sides") & 63;
            wake();
        }
    }
}
