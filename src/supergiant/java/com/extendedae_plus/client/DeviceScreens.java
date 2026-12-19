package com.extendedae_plus.client;

import com.extendedae_plus.cutter.CutterMenu;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.provider.ControllerMenu;
import com.extendedae_plus.storage.TagInterfaceMenu;
import com.extendedae_plus.storage.TagInterfaceTile;
import com.extendedae_plus.wireless.RadioMenu;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.nbt.NBTTagCompound;

public final class DeviceScreens {
    private DeviceScreens() {}

    public static GuiScreen create(net.minecraft.inventory.Container menu) {
        if (menu instanceof ControllerMenu controller) {
            return new ControllerScreen(controller);
        }
        if (menu instanceof RadioMenu radio) {
            return new RadioScreen(radio);
        }
        if (menu instanceof CutterMenu cutter) {
            return new CutterScreen(cutter);
        }
        if (menu instanceof TagInterfaceMenu tag) {
            return new TagInterface(tag);
        }
        return null;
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
