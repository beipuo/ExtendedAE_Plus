package com.extendedae_plus.client;

import ae2.api.client.PatternProviderGuiInitEvent;
import ae2.client.gui.style.Blitter;
import ae2.container.implementations.ContainerPatternProvider;
import ae2.client.gui.widgets.DynamicIconButton;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.provider.BatchSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.List;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID, value = Side.CLIENT)
public final class ProviderControls {
    private static ProviderControls editor;
    private final GuiScreen screen;
    private final ContainerPatternProvider menu;
    private final GuiTextField limit;
    private final GuiButton apply;
    private final int x, y;

    private ProviderControls(GuiScreen screen, ContainerPatternProvider menu) {
        this.screen = screen;
        this.menu = menu;
        x = (screen.width - 220) / 2;
        y = (screen.height - 70) / 2;
        limit = new GuiTextField(0, Minecraft.getMinecraft().fontRenderer, x + 10, y + 24, 124, 16);
        limit.setMaxStringLength(10);
        limit.setValidator(ProviderControls::validNumber);
        limit.setText(Integer.toString(settings().inputLimit()));
        limit.setFocused(true);
        limit.setSelectionPos(0);
        apply = new GuiButton(0, x + 140, y + 23, 70, 18, I18n.format("gui.extendedae_plus.apply"));
    }

    static boolean validNumber(String text) {
        return text.isEmpty() || text.length() <= 10 && text.chars().allMatch(c -> c >= '0' && c <= '9')
                && Long.parseLong(text) <= Integer.MAX_VALUE;
    }

    static void drawBatchIcon(boolean enabled, int x, int y, int size, int depth) {
        // This port uses the legacy batch limit, without machine-aware dispatch.
        Blitter.texture(ExtendedAEPlus.id("textures/gui/smart_doubling_modes.png"), 48, 16)
                .src(enabled ? 32 : 0, 0, 16, 16).dest(x, y, size, size).zOffset(depth).blit();
    }

    private static BatchSettings settings() {
        var player = Minecraft.getMinecraft().player;
        if (player != null && player.openContainer instanceof ContainerPatternProvider menu) {
            return ((BatchSettings.View) menu).eaep$settings();
        }
        return BatchSettings.defaults();
    }

    @SubscribeEvent
    public static void addButton(PatternProviderGuiInitEvent event) {
        if (event.getHost().isReadOnly()) return;
        event.addToLeftToolbar(new DynamicIconButton(
                () -> null,
                new TextComponentTranslation("gui.extendedae_plus.batch_title"),
                () -> List.of(new TextComponentTranslation("gui.extendedae_plus.batch_title"),
                        new TextComponentTranslation("gui.extendedae_plus.batch_toggle",
                                new TextComponentTranslation("gui.extendedae_plus." + (settings().enabled() ? "on" : "off"))),
                        new TextComponentTranslation("gui.extendedae_plus.batch_edit", settings().inputLimit())),
                () -> {
                    var client = Minecraft.getMinecraft();
                    if (client.player != null && client.player.openContainer instanceof ContainerPatternProvider menu) {
                        MenuNetwork.send(menu, 0, new NBTTagCompound());
                    }
                }) {
            @Override
            public void drawButton(Minecraft client, int mouseX, int mouseY, float ticks) {
                super.drawButton(client, mouseX, mouseY, ticks);
                if (!visible) return;
                int offset = hovered ? 1 : 0;
                if (isHalfSize()) {
                    // Match AE2S's half-pixel toolbar movement without rounding the origin.
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(x + 0.25F, y + (1 + offset) * 0.5F, 0F);
                    drawBatchIcon(settings().enabled(), 0, 0, 8, 20);
                    GlStateManager.popMatrix();
                } else {
                    drawBatchIcon(settings().enabled(), x, y + 1 + offset, 16, 3);
                }
            }

            @Override
            public boolean mousePressed(Minecraft client, int x, int y) {
                boolean pressed = super.mousePressed(client, x, y);
                if (pressed && Mouse.getEventButton() == 1 && client.player != null
                        && client.player.openContainer instanceof ContainerPatternProvider menu) {
                    editor = new ProviderControls(client.currentScreen, menu);
                }
                return pressed;
            }
        });
    }

    private void submit() {
        if (limit.getText().isEmpty()) return;
        var data = new NBTTagCompound();
        data.setInteger("limit", Integer.parseInt(limit.getText()));
        MenuNetwork.send(menu, 1, data);
        editor = null;
    }

    @SubscribeEvent
    public static void closed(GuiOpenEvent event) {
        editor = null;
    }

    @SubscribeEvent
    public static void resize(GuiScreenEvent.InitGuiEvent.Post event) {
        if (editor != null && event.getGui() == editor.screen) editor = new ProviderControls(editor.screen, editor.menu);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (editor == null || event.getGui() != editor.screen) return;
        event.setCanceled(true);
        if (!Keyboard.getEventKeyState()) return;
        int key = Keyboard.getEventKey();
        if (key == Keyboard.KEY_ESCAPE) editor = null;
        else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) editor.submit();
        else editor.limit.textboxKeyTyped(Keyboard.getEventCharacter(), key);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (editor == null || event.getGui() != editor.screen) return;
        event.setCanceled(true);
        if (!Mouse.getEventButtonState()) return;
        Minecraft mc = Minecraft.getMinecraft();
        int x = Mouse.getEventX() * editor.screen.width / mc.displayWidth;
        int y = editor.screen.height - Mouse.getEventY() * editor.screen.height / mc.displayHeight - 1;
        if (x < editor.x || y < editor.y || x >= editor.x + 220 || y >= editor.y + 70) editor = null;
        else if (editor.apply.mousePressed(mc, x, y)) editor.submit();
        else editor.limit.mouseClicked(x, y, Mouse.getEventButton());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (editor == null || event.getGui() != editor.screen) return;
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.pushMatrix();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.translate(0, 0, 350);
        int x = editor.x, y = editor.y;
        net.minecraft.client.gui.Gui.drawRect(0, 0, editor.screen.width, editor.screen.height, 0x88000000);
        DeviceScreen.panel(x, y, 220, 70);
        mc.fontRenderer.drawString(I18n.format("gui.extendedae_plus.input_limit"), x + 9, y + 8, 0x34343a);
        mc.fontRenderer.drawString(I18n.format("gui.extendedae_plus.limit_hint"), x + 9, y + 50, 0x46464c);
        editor.limit.drawTextBox();
        editor.apply.enabled = !editor.limit.getText().isEmpty();
        editor.apply.drawButton(mc, event.getMouseX(), event.getMouseY(), event.getRenderPartialTicks());
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }
}
