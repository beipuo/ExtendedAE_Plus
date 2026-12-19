package com.extendedae_plus.client;

import com.extendedae_plus.matrix.MatrixMenu;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.nbt.NBTTagCompound;

final class MatrixScreen extends DeviceScreen<MatrixMenu> {
    private GuiButton previous;
    private GuiButton next;

    MatrixScreen(MatrixMenu menu) {
        super(menu, 176, 242);
    }

    @Override
    protected void createControls() {
        previous = button(0, 8, 20, 20, "<");
        next = button(1, 148, 20, 20, ">");
    }

    @Override
    protected void refresh(NBTTagCompound state) {
        previous.enabled = state.getInteger("page") > 1;
        next.enabled = state.getInteger("page") < state.getInteger("pages");
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int x, int y) {
        fontRenderer.drawString(net.minecraft.client.resources.I18n.format("eaep.matrix.name"), 8, 7, 0x34343a);
        var state = menu.state();
        String page = state.getInteger("page") + " / " + state.getInteger("pages");
        fontRenderer.drawString(page, 88 - fontRenderer.getStringWidth(page) / 2, 26, 0x34343a);
    }
}
