package com.extendedae_plus.client;

import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.wireless.RadioMenu;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.nbt.NBTTagCompound;

final class RadioScreen extends DeviceScreen<RadioMenu> {
    private GuiTextField input;
    private GuiButton mode;
    private GuiButton lock;
    private GuiButton apply;
    private final GuiButton[] labels = new GuiButton[5];
    private String deleteConfirmation = "";

    RadioScreen(RadioMenu menu) {
        super(menu, 226, menu.tile.isLabeled() ? 218 : 107);
    }

    @Override
    protected void createControls() {
        boolean labeled = menu.tile.isLabeled();
        input = field(9, 40, 140, labeled ? 64 : 19);
        apply = button(0, 154, 39, 64, tr(labeled ? "join" : "apply"));
        if (labeled) {
            for (int i = 0; i < labels.length; i++) {
                labels[i] = button(10 + i, 8, 64 + 19 * i, 210, "");
            }
            button(3, 8, 162, 42, "<");
            button(4, 176, 162, 42, ">");
            button(1, 8, 190, 101, tr("disconnect"));
            lock = button(2, 117, 190, 101, tr("delete"));
        } else {
            input.setValidator(s -> s.isEmpty() || s.matches("[0-9]{1,19}"));
            mode = button(1, 8, 67, 101, "");
            lock = button(2, 117, 67, 101, "");
        }
    }

    @Override
    protected void loadFields(NBTTagCompound data) {
        input.setText(menu.tile.isLabeled() ? data.getString("label") : Long.toString(data.getLong("frequency")));
    }

    @Override
    protected void refresh(NBTTagCompound data) {
        boolean editable = data.getBoolean("editable");
        for (var button : buttonList) {
            button.enabled = editable;
        }
        if (menu.tile.isLabeled()) {
            var rows = data.getTagList("rows", 8);
            for (int i = 0; i < labels.length; i++) {
                labels[i].visible = i < rows.tagCount();
                if (labels[i].visible) {
                    labels[i].displayString = fontRenderer.trimStringToWidth(rows.getStringTagAt(i), 198);
                }
            }
            lock.displayString = tr(!deleteConfirmation.isEmpty() && deleteConfirmation.equals(input.getText()) ? "confirm" : "delete");
        } else {
            mode.displayString = tr(data.getBoolean("master") ? "master" : "slave");
            lock.displayString = tr(data.getBoolean("locked") ? "unlock" : "lock");
            mode.enabled = apply.enabled = editable && !data.getBoolean("locked");
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        NBTTagCompound data = new NBTTagCompound();
        int action = button.id;
        if (menu.tile.isLabeled()) {
            if (action >= 10) {
                input.setText(menu.state().getTagList("rows", 8).getStringTagAt(action - 10));
                action = 5;
            }
            if (action == 2 && !input.getText().equals(deleteConfirmation)) {
                deleteConfirmation = input.getText();
                return;
            }
            deleteConfirmation = "";
            data.setString("label", input.getText());
        } else if (action == 0) {
            try {
                data.setLong("frequency", Long.parseLong(input.getText()));
            } catch (NumberFormatException invalid) {
                input.setText(Long.toString(menu.state().getLong("frequency")));
                return;
            }
        }
        MenuNetwork.send(menu, action, data);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int x, int y) {
        super.drawGuiContainerForegroundLayer(x, y);
        var state = menu.state();
        String status = tr(state.getBoolean("linked") ? "linked" : "offline");
        if (menu.tile.isLabeled()) {
            status += "  " + tr("online", state.getInteger("online")) + "  " + state.getString("label");
            drawCenteredString(fontRenderer, (state.getInteger("page") + 1) + " / " + state.getInteger("pages"),
                    xSize / 2, 167, 0xffffff);
        } else {
            status += "   " + tr("frequency", state.getLong("frequency"));
        }
        fontRenderer.drawString(fontRenderer.trimStringToWidth(status, 208), 8, 23, 0x34343a);
    }
}
