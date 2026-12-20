package com.extendedae_plus.client;

import ae2.client.gui.me.common.GuiMEStorage;
import ae2.api.client.StorageCellModels;
import ae2.client.gui.me.patternaccess.AbstractPatternAccessTerm;
import ae2.client.gui.widgets.ITextFieldGui;
import ae2.core.AEConfig;
import ae2.core.network.clientbound.IProviderSelectionPageReceiver;
import ae2.integration.abstraction.ItemListMod;
import ae2.integration.modules.hei.GenericIngredientHelper;
import ae2.client.render.crafting.CraftingCubeModel;
import com.extendedae_plus.AcceleratorTier;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import com.extendedae_plus.Content;
import com.extendedae_plus.ExtendedAEPlus;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.Item;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID, value = Side.CLIENT)
public final class ClientEvents {
    private static final KeyBinding SEARCH = new KeyBinding("key.extendedae_plus.fill_search",
            KeyConflictContext.GUI, Keyboard.KEY_F, "key.categories.extendedae_plus");

    private ClientEvents() {}

    @SubscribeEvent
    public static void stitchAccelerators(TextureStitchEvent.Pre event) {
        for (var tier : AcceleratorTier.values()) {
            new CraftingCubeModel(tier.getVisualDefinition()).getTextures().forEach(event.getMap()::registerSprite);
        }
    }

    // AE2S registers its built-in formed models under ae2, not the addon namespace.
    @SubscribeEvent
    public static void bakeAccelerators(ModelBakeEvent event) {
        for (var tier : AcceleratorTier.values()) {
            var model = new CraftingCubeModel(tier.getVisualDefinition());
            var baked = model.bake(model.getDefaultState(), DefaultVertexFormats.BLOCK, ModelLoader.defaultTextureGetter());
            for (boolean powered : new boolean[]{false, true}) {
                var key = new ModelResourceLocation(tier.id(), "formed=true,powered=" + powered);
                event.getModelRegistry().putObject(key, baked);
            }
        }
    }

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        for (Item item : Content.ITEMS) {
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
        }
        ClientRegistry.registerKeyBinding(SEARCH);
        StorageCellModels.registerModel(Content.INFINITY_CELL, ExtendedAEPlus.id("block/drive/cells/infinity_biginteger_cell"));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void fillSearch(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!Keyboard.getEventKeyState() || Keyboard.isRepeatEvent() || SEARCH.getKeyCode() == Keyboard.KEY_NONE
                || Keyboard.getEventKey() != SEARCH.getKeyCode() || GuiScreen.isCtrlKeyDown()
                || !ItemListMod.isEnabled() || ItemListMod.hasSearchFocus()) {
            return;
        }
        GuiScreen screen = event.getGui();
        if (!(screen instanceof GuiMEStorage<?> || screen instanceof AbstractPatternAccessTerm<?>)) {
            return;
        }
        if (screen instanceof IProviderSelectionPageReceiver selection && selection.getProviderSelectionOverlay().isVisible()) {
            return;
        }
        var stack = GenericIngredientHelper.ingredientToStack(GenericIngredientHelper.getHoveredInBookmark());
        if (stack == null) {
            return;
        }
        String text = GuiScreen.isAltKeyDown() ? "@" + stack.what().getModId()
                : TextFormatting.getTextWithoutFormattingCodes(stack.what().getDisplayName().getUnformattedText());
        if (text == null || text.isEmpty()) {
            return;
        }
        ITextFieldGui terminal = (ITextFieldGui) screen;
        if (screen instanceof GuiMEStorage<?>) {
            var field = terminal.getTextFields().iterator().next();
            field.setText(text);
            if (AEConfig.instance().isUseExternalSearch() || AEConfig.instance().isSyncWithExternalSearch()) {
                ItemListMod.setSearchText(text);
            }
        } else {
            // AE2S exposes the group, input and output fields in that order.
            var output = terminal.getTextFields().stream().skip(2).findFirst();
            if (output.isEmpty()) {
                return;
            }
            output.get().setText(text);
        }
        event.setCanceled(true);
    }
}

