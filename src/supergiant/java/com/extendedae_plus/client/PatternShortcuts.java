package com.extendedae_plus.client;

import ae2.client.gui.me.patternaccess.AbstractPatternAccessTerm;
import ae2.client.gui.me.patternencode.GuiPatternEncodingTerm;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.mixin.PatternTerminalAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID, value = Side.CLIENT)
public final class PatternShortcuts {
    private static boolean foldEmptyRows;

    private PatternShortcuts() {}

    public static boolean foldEmptyRows() {
        return foldEmptyRows;
    }

    @SubscribeEvent
    public static void shortcuts(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!Keyboard.getEventKeyState() || Keyboard.isRepeatEvent()) return;
        var client = Minecraft.getMinecraft();
        if (client.player == null) return;
        if (event.getGui() instanceof PatternTerminalAccess terminal
                && Keyboard.getEventKey() == Keyboard.KEY_F8) {
            foldEmptyRows = !foldEmptyRows;
            terminal.eaep$refreshLayout();
            client.player.sendStatusMessage(new TextComponentTranslation(
                    foldEmptyRows ? "eaep.pattern.fold_on" : "eaep.pattern.fold_off"), true);
            event.setCanceled(true);
        } else if (event.getGui() instanceof GuiPatternEncodingTerm
                && Keyboard.getEventKey() == Keyboard.KEY_Z && GuiScreen.isCtrlKeyDown()
                && !GuiScreen.isShiftKeyDown() && !GuiScreen.isAltKeyDown()) {
            MenuNetwork.send(client.player.openContainer, 4, new NBTTagCompound());
            event.setCanceled(true);
        }
    }
}
