package com.extendedae_plus.cutter;

import ae2.api.config.Settings;
import ae2.api.config.YesNo;
import ae2.api.util.IConfigManager;
import ae2.container.GuiIds;
import ae2.container.SlotSemantics;
import ae2.container.guisync.GuiSync;
import ae2.container.implementations.UpgradeableContainer;
import ae2.container.interfaces.IProgressProvider;
import ae2.container.slot.AppEngSlot;
import ae2.container.slot.OutputSlot;
import ae2.core.gui.locator.TileLocator;
import ae2.core.network.serverbound.SwitchGuisPacket;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;

public final class CutterMenu extends UpgradeableContainer<CutterTile> implements IProgressProvider {
    private static final String OUTPUT_SIDES = "eaepOutputSides";

    @GuiSync(3) public int progress;
    @GuiSync(8) public YesNo autoExport = YesNo.NO;

    public CutterMenu(EntityPlayer player, CutterTile tile) {
        super(player.inventory, tile);
        setLocator(new TileLocator(tile.getPos()));
        // AE2S only accepts the standard client switch packet from its own machine menus.
        registerClientAction(OUTPUT_SIDES, () -> {
            if (player.openContainer == this && canInteractWith(player) && tile.isAutoExportEnabled()) {
                SwitchGuisPacket.openSubGui(player, getLocator(), GuiIds.GuiKey.OUTPUT_SIDES);
            }
        });
    }

    public void openOutputSides() {
        sendClientAction(OUTPUT_SIDES);
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        var tile = getHost();
        return player == getPlayerInventory().player && player.world == tile.getWorld()
                && !tile.isInvalid() && player.getDistanceSqToCenter(tile.getPos()) <= 64
                && player.world.getTileEntity(tile.getPos()) == tile
                && player.canPlayerEdit(tile.getPos(), EnumFacing.UP, ItemStack.EMPTY)
                && super.canInteractWith(player);
    }

    @Override
    protected void setupInventorySlots() {
        var inventory = getHost().getInternalInventory();
        addSlot(new AppEngSlot(inventory, 0, 0, 0) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return CuttingRecipes.find(stack) != null && super.isItemValid(stack);
            }
        }, SlotSemantics.MACHINE_INPUT);
        addSlot(new OutputSlot(inventory, 1, 0, 0), SlotSemantics.MACHINE_OUTPUT);
    }

    @Override
    protected int getPlayerInventoryTop() {
        return 99;
    }

    @Override
    protected void loadSettingsFromHost(IConfigManager config) {
        autoExport = config.getSetting(Settings.AUTO_EXPORT);
    }

    @Override
    protected void standardDetectAndSendChanges() {
        if (isServerSide()) {
            progress = getHost().processingTicks();
        }
        super.standardDetectAndSendChanges();
    }

    @Override
    public int getCurrentProgress() {
        return progress;
    }

    @Override
    public int getMaxProgress() {
        return CutterTile.DURATION;
    }
}
