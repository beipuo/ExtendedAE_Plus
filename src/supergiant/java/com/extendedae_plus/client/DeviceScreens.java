package com.extendedae_plus.client;

import com.extendedae_plus.ExtendedAEPlus;
import ae2.api.upgrades.Upgrades;
import com.extendedae_plus.cutter.CutterMenu;
import com.extendedae_plus.menu.DeviceMenu;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.provider.ControllerMenu;
import com.extendedae_plus.storage.TagInterfaceMenu;
import com.extendedae_plus.storage.TagInterfaceTile;
import com.extendedae_plus.wireless.RadioMenu;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

public final class DeviceScreens {
    private DeviceScreens() {}

    public static GuiScreen create(DeviceMenu<?> menu) {
        if (menu instanceof ControllerMenu controller) {
            return new ControllerScreen(controller);
        }
        if (menu instanceof RadioMenu radio) {
            return new RadioScreen(radio);
        }
        if (menu instanceof CutterMenu cutter) {
            return new Cutter(cutter);
        }
        if (menu instanceof TagInterfaceMenu tag) {
            return new TagInterface(tag);
        }
        return null;
    }

    private static final class Cutter extends DeviceScreen<CutterMenu> {
        private static final ResourceLocation BACKGROUND = ExtendedAEPlus.id("textures/guis/circuit_cutter.png");
        private ae2.client.gui.widgets.SettingToggleButton<ae2.api.config.YesNo> automatic;
        private ae2.client.gui.widgets.ActionButton outputSides;
        private static final ae2.client.gui.style.Blitter UPGRADES =
                ae2.client.gui.style.Blitter.texture("guis/extra_panels.png", 128, 128);

        private ae2.client.gui.widgets.VerticalButtonBar toolbar;

        Cutter(CutterMenu menu) {
            super(menu, 176, 183);
        }

        @Override
        protected void createControls() {
            automatic = addButton(new ae2.client.gui.widgets.SettingToggleButton<>(
                    ae2.api.config.Settings.AUTO_EXPORT, ae2.api.config.YesNo.NO,
                    (button, backwards) -> MenuNetwork.send(menu, 0, new NBTTagCompound())));
            outputSides = addButton(new ae2.client.gui.widgets.ActionButton(ae2.api.config.ActionItems.OUTPUT_SIDES,
                    () -> MenuNetwork.send(menu, 7, new NBTTagCompound())));
            outputSides.setVisibility(false);
            toolbar = new ae2.client.gui.widgets.VerticalButtonBar();
            toolbar.add(automatic);
            toolbar.add(outputSides);
            layoutToolbar();
        }

        private void layoutToolbar() {
            // AE2S common.json anchors the toolbar at (3, 1). GuiContainer can move after initGui.
            toolbar.setPosition(new ae2.client.Point(guiLeft + 3, guiTop + 1));
            toolbar.updateBeforeRender();

        }

        @Override
        protected void actionPerformed(GuiButton button) {
            if (button != automatic && button != outputSides) super.actionPerformed(button);
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            super.drawScreen(mouseX, mouseY, partialTicks);
            if (isEmptyUpgradeSlot(mouseX, mouseY)) {
                var lines = Upgrades.getTooltipLinesForInventory(menu.tile.getUpgrades());
                if (!lines.isEmpty()) drawHoveringText(lines.stream().map(net.minecraft.util.text.ITextComponent::getFormattedText).toList(), mouseX, mouseY);
            }
            for (var button : java.util.List.of(automatic, outputSides)) {
                if (button.visible && button.isMouseOver()) {
                    var tooltip = button.getTooltipMessage().stream()
                            .map(net.minecraft.util.text.ITextComponent::getFormattedText).toList();
                    drawHoveringText(tooltip, mouseX, mouseY);
                    break;
                }
            }
        }

        private boolean isEmptyUpgradeSlot(int mouseX, int mouseY) {
            for (int i = 0; i < menu.upgradeSlots; i++) {
                var slot = menu.getSlot(2 + i);
                if (!slot.getHasStack() && mouseX >= guiLeft + slot.xPos && mouseX < guiLeft + slot.xPos + 16
                        && mouseY >= guiTop + slot.yPos && mouseY < guiTop + slot.yPos + 16) return true;
            }
            return false;
        }

        @Override
        protected void refresh(NBTTagCompound data) {
            boolean exporting = data.getBoolean("auto");
            automatic.set(exporting ? ae2.api.config.YesNo.YES : ae2.api.config.YesNo.NO);
            outputSides.setVisibility(exporting);

        }

        @Override
        protected void drawGuiContainerBackgroundLayer(float ticks, int mouseX, int mouseY) {
            GlStateManager.color(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(BACKGROUND);
            drawTexturedModalRect(guiLeft, guiTop, 0, 0, 176, 87);
            for (int y = 87; y < 96; y++) {
                drawTexturedModalRect(guiLeft, guiTop + y, 0, 86, 176, 1);
            }
            drawTexturedModalRect(guiLeft, guiTop + 96, 0, 87, 176, 80);
            for (int y = 176; y < 178; y++) {
                drawTexturedModalRect(guiLeft, guiTop + y, 0, 166, 176, 1);
            }
            drawTexturedModalRect(guiLeft, guiTop + 178, 0, 167, 176, 5);
            int height = menu.state().getInteger("progress") * 18 / 200;
            drawTexturedModalRect(guiLeft + 131, guiTop + 54 - height, 176, 18 - height, 6, height);
            var upgrades = UPGRADES;
            int panelX = guiLeft + 178;
            int panelY = guiTop;
            for (int i = 0; i < menu.upgradeSlots; i++) {
                boolean top = i == 0;
                boolean bottom = i == menu.upgradeSlots - 1;
                int sourceY = top ? 0 : 5;
                int sourceHeight = 18 + (top ? 5 : 0) + (bottom ? 7 : 0);
                int destinationY = panelY + (top ? 1 : 6) + 18 * i;
                upgrades.copy().src(0, sourceY, 27, sourceHeight).dest(panelX, destinationY).blit();
            }
            layoutToolbar();
            toolbar.drawBackgroundLayer(new java.awt.Rectangle(0, 0, width, height), new ae2.client.Point(mouseX, mouseY));
        }

        @Override
        protected void drawGuiContainerForegroundLayer(int x, int y) {
            super.drawGuiContainerForegroundLayer(x, y);
            fontRenderer.drawString(tr("parallel", menu.state().getInteger("parallel")), 8, 21, 0x494949);
        }
    }

    private static final class TagInterface extends DeviceScreen<TagInterfaceMenu> {
        private GuiTextField white;
        private GuiTextField black;

        TagInterface(TagInterfaceMenu menu) {
            super(menu, 242, 124);
        }

        @Override
        protected void createControls() {
            white = field(9, 32, 224, TagInterfaceTile.MAX_LENGTH);
            black = field(9, 66, 224, TagInterfaceTile.MAX_LENGTH);
            button(0, 165, 96, 68, tr("apply"));
        }

        @Override
        protected void loadFields(NBTTagCompound data) {
            white.setText(data.getString("white"));
            black.setText(data.getString("black"));
        }

        @Override
        protected void actionPerformed(GuiButton button) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("white", white.getText());
            tag.setString("black", black.getText());
            MenuNetwork.send(menu, 0, tag);
            mc.player.closeScreen();
        }

        @Override
        protected void drawGuiContainerForegroundLayer(int x, int y) {
            super.drawGuiContainerForegroundLayer(x, y);
            fontRenderer.drawString(tr("white"), 9, 21, 0x34343a);
            fontRenderer.drawString(tr("black"), 9, 55, 0x34343a);
            fontRenderer.drawString("ingot* | dust* | ae2:*", 9, 101, 0x555555);
        }
    }
}

