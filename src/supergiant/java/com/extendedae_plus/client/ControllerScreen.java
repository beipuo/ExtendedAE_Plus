package com.extendedae_plus.client;

import ae2.client.gui.style.Blitter;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.provider.ControllerMenu;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.nbt.NBTTagCompound;

final class ControllerScreen extends DeviceScreen<ControllerMenu> {
    private GuiTextField limit;
    private GuiButton blocking, strong, smart, batch;

    ControllerScreen(ControllerMenu menu) {
        super(menu, 248, 166);
    }

    @Override
    protected void createControls() {
        blocking = button(ControllerMenu.BLOCKING, 9, 37, 113, "");
        strong = button(ControllerMenu.STRONG, 126, 37, 113, "");
        smart = button(ControllerMenu.SMART, 27, 58, 95, "");
        batch = button(ControllerMenu.BATCH, 144, 58, 95, "");
        button(ControllerMenu.ALL_ON, 9, 81, 113, tr("all_on"));
        button(ControllerMenu.ALL_OFF, 126, 81, 113, tr("all_off"));
        limit = field(10, 118, 142, 10);
        limit.setValidator(ProviderControls::validNumber);
        button(ControllerMenu.LIMIT, 157, 117, 82, tr("apply"));
    }

    @Override
    protected void loadFields(NBTTagCompound data) {
        int value = data.getInteger("limit");
        limit.setText(value < 0 ? "" : Integer.toString(value));
    }

    @Override
    protected void refresh(NBTTagCompound data) {
        blocking.displayString = tr("blocking", data.getInteger("blocking"));
        strong.displayString = tr("strong", data.getInteger("strong"));
        smart.displayString = tr("smart", data.getInteger("smart"));
        batch.displayString = tr("batch", data.getInteger("batch"));
        for (var button : buttonList) {
            button.enabled = data.getInteger("providers") > 0 && (button.id != ControllerMenu.LIMIT || !limit.getText().isEmpty());
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        var data = new NBTTagCompound();
        if (button.id == ControllerMenu.LIMIT) {
            if (limit.getText().isEmpty()) return;
            data.setInteger("limit", Integer.parseInt(limit.getText()));
        }
        MenuNetwork.send(menu, button.id, data);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int x, int y) {
        super.drawGuiContainerForegroundLayer(x, y);
        var state = menu.state();
        int providers = state.getInteger("providers");
        int smartCount = state.getInteger("smart");
        int batchCount = state.getInteger("batch");
        // Mixed states have no single on/off icon. Keep the enabled counts visible.
        if (smartCount == 0 || smartCount == providers) {
            Blitter.texture(ExtendedAEPlus.id("textures/gui/smart_blocking_modes.png"), 32, 16)
                    .src(smartCount > 0 ? 16 : 0, 0, 16, 16).dest(9, 59, 16, 16).blit();
        }
        if (batchCount == 0 || batchCount == providers) {
            ProviderControls.drawBatchIcon(batchCount > 0, 126, 59, 16, 3);
        }
        String status = state.getBoolean("active") ? tr("providers", state.getInteger("providers")) : tr("offline");
        fontRenderer.drawString(status, 9, 22, 0x34343a);
        fontRenderer.drawString(tr("input_limit"), 9, 105, 0x34343a);
        fontRenderer.drawString(tr("limit_hint"), 9, 144, 0x46464c);
    }
}
