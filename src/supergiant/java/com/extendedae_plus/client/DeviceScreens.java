package com.extendedae_plus.client;

import com.extendedae_plus.ExtendedAEPlus;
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
import net.minecraft.util.EnumFacing;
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
        private GuiButton automatic;
        private final GuiButton[] sides = new GuiButton[6];

        Cutter(CutterMenu menu) {
            super(menu, 176, 172);
        }

        @Override
        protected void createControls() {
            automatic = button(0, 8, 63, 65, "");
            for (EnumFacing side : EnumFacing.VALUES) {
                int i = side.getIndex();
                sides[i] = button(i + 1, 75 + i * 16, 63, 16, "");
            }
        }

        @Override
        protected void refresh(NBTTagCompound data) {
            automatic.displayString = tr("auto", toggle(data.getBoolean("auto")));
            for (EnumFacing side : EnumFacing.VALUES) {
                int i = side.getIndex();
                boolean enabled = (data.getInteger("sides") & 1 << i) != 0;
                sides[i].displayString = (enabled ? "§a" : "§7") + tr("side." + side.getName());
            }
        }

        @Override
        protected void drawGuiContainerBackgroundLayer(float ticks, int mouseX, int mouseY) {
            GlStateManager.color(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(BACKGROUND);
            drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
            int height = menu.state().getInteger("progress") * 18 / 200;
            drawTexturedModalRect(guiLeft + 131, guiTop + 54 - height, 176, 18 - height, 6, height);
            panel(guiLeft + 175, guiTop + 4, 26, 80);
            for (int i = 0; i < 4; i++) {
                slot(guiLeft + 180, guiTop + 9 + 18 * i);
            }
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
