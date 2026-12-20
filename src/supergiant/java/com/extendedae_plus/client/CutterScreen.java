package com.extendedae_plus.client;

import ae2.api.config.ActionItems;
import ae2.container.GuiIds;
import ae2.core.network.InitNetwork;
import ae2.core.network.serverbound.SwitchGuisPacket;
import ae2.api.config.Settings;
import ae2.api.config.YesNo;
import ae2.client.gui.implementations.GuiUpgradeable;
import ae2.client.gui.style.GuiStyleManager;
import ae2.client.gui.widgets.ActionButton;
import ae2.client.gui.widgets.ProgressBar;
import ae2.client.gui.widgets.ServerSettingToggleButton;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.cutter.CutterMenu;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;

final class CutterScreen extends GuiUpgradeable<CutterMenu> {
    private static final ResourceLocation MACHINE = ExtendedAEPlus.id("textures/guis/circuit_cutter.png");
    private final ServerSettingToggleButton<YesNo> autoExport;
    private final ActionButton outputSides;
    private final ProgressBar progressBar;
    private int lastPercent = -1;

    CutterScreen(CutterMenu menu) {
        super(menu, menu.getPlayerInventory(), GuiStyleManager.loadStyleDoc("/screens/eaep_circuit_cutter.json"));
        progressBar = new ProgressBar(menu, style.getImage("progressBar"), ProgressBar.Direction.VERTICAL);
        widgets.add("progressBar", progressBar);
        autoExport = addToLeftToolbar(new ServerSettingToggleButton<>(Settings.AUTO_EXPORT, YesNo.NO));
        outputSides = addToLeftToolbar(new ActionButton(ActionItems.OUTPUT_SIDES, () ->
                InitNetwork.sendToServer(SwitchGuisPacket.openSubGui(GuiIds.GuiKey.OUTPUT_SIDES))));
        outputSides.setVisibility(false);
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        autoExport.set(container.autoExport);
        outputSides.setVisibility(container.autoExport == YesNo.YES);
        int percent = container.getCurrentProgress() * 100 / container.getMaxProgress();
        if (percent != lastPercent) {
            lastPercent = percent;
            progressBar.setFullMsg(new TextComponentString(percent + "%"));
        }
    }

    @Override
    public void drawBG(int x, int y, int mouseX, int mouseY, float partialTicks) {
        // Keep the assembler inventory and hotbar aligned to common/player_inventory.json.
        super.drawBG(x, y, mouseX, mouseY, partialTicks);
        GlStateManager.color(1, 1, 1, 1);
        bindTexture(MACHINE);
        drawTexturedModalRect(x, y, 0, 0, 176, 87);
    }
}
