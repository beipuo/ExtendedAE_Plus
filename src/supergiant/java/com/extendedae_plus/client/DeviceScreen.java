package com.extendedae_plus.client;

import com.extendedae_plus.menu.DeviceMenu;
import com.extendedae_plus.menu.MenuNetwork;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public abstract class DeviceScreen<M extends DeviceMenu<?>> extends GuiContainer {
    protected final M menu;
    protected final List<GuiTextField> fields = new ArrayList<>();
    private boolean loaded;

    protected DeviceScreen(M menu, int width, int height) {
        super(menu);
        this.menu = menu;
        xSize = width;
        ySize = height;
    }

    @Override
    public void initGui() {
        super.initGui();
        fields.clear();
        loaded = false;
        createControls();
        Keyboard.enableRepeatEvents(!fields.isEmpty());
    }

    protected abstract void createControls();

    protected void loadFields(NBTTagCompound data) {}

    protected void refresh(NBTTagCompound data) {}

    protected String tr(String key, Object... args) {
        return I18n.format("gui.extendedae_plus." + key, args);
    }

    protected String toggle(boolean on) {
        return tr(on ? "on" : "off");
    }

    protected GuiButton button(int id, int x, int y, int width, String label) {
        return addButton(new GuiButton(id, guiLeft + x, guiTop + y, width, 18, label));
    }

    protected GuiTextField field(int x, int y, int width, int max) {
        GuiTextField input = new GuiTextField(fields.size(), fontRenderer, guiLeft + x, guiTop + y, width, 16);
        input.setMaxStringLength(max);
        fields.add(input);
        return input;
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        fields.forEach(GuiTextField::updateCursorCounter);
        if (!menu.state().isEmpty()) {
            if (!loaded) {
                loadFields(menu.state());
                loaded = true;
            }
            refresh(menu.state());
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        super.onGuiClosed();
    }

    @Override
    protected void keyTyped(char typed, int key) throws IOException {
        if (key != Keyboard.KEY_ESCAPE) {
            for (GuiTextField field : fields) {
                if (field.textboxKeyTyped(typed, key)) {
                    return;
                }
            }
        }
        super.keyTyped(typed, key);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        for (GuiTextField field : fields) {
            field.mouseClicked(x, y, button);
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        MenuNetwork.send(menu, button.id, new NBTTagCompound());
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        fields.forEach(GuiTextField::drawTextBox);
        renderHoveredToolTip(mouseX, mouseY);
    }

    protected static void panel(int x, int y, int width, int height) {
        drawRect(x, y, x + width, y + height, 0xff17191e);
        drawRect(x + 1, y + 1, x + width - 2, y + height - 2, 0xfff0eff5);
        drawRect(x + 3, y + 3, x + width - 2, y + height - 2, 0xffc6c6c6);
    }

    protected static void slot(int x, int y) {
        drawRect(x - 1, y - 1, x + 17, y + 17, 0xffffffff);
        drawRect(x - 1, y - 1, x + 16, y + 16, 0xff373737);
        drawRect(x, y, x + 16, y + 16, 0xff8b8b8b);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float ticks, int mouseX, int mouseY) {
        panel(guiLeft, guiTop, xSize, ySize);
        for (var s : menu.inventorySlots) {
            slot(guiLeft + s.xPos, guiTop + s.yPos);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int x, int y) {
        fontRenderer.drawString(menu.tile.getItemFromTile().getDisplayName(), 8, 7, 0x34343a);
    }
}
