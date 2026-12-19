package com.extendedae_plus.client;

import com.extendedae_plus.Content;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.cutter.CuttingRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.item.ItemStack;

import java.util.Arrays;
import java.util.List;

@JEIPlugin
public final class CutterJei implements IModPlugin {
    private static final String UID = "extendedae_plus.circuit_cutter";

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        var texture = ExtendedAEPlus.id("textures/guis/circuit_cutter.png");
        registry.addRecipeCategories(new Category(registry.getJeiHelpers().getGuiHelper().createDrawable(texture, 36, 28, 110, 34)));
    }

    @Override
    public void register(IModRegistry registry) {
        registry.addRecipes(CuttingRecipes.all().stream().map(Wrapper::new).toList(), UID);
        registry.addRecipeCatalyst(new ItemStack(Content.CUTTER), UID);
        registry.addRecipeClickArea(CutterScreen.class, 131, 36, 6, 18, UID);
    }

    private record Wrapper(CuttingRecipes.Recipe recipe) implements IRecipeWrapper {
        @Override
        public void getIngredients(IIngredients ingredients) {
            var choices = Arrays.stream(recipe.input().getMatchingStacks()).map(ItemStack::copy).toList();
            ingredients.setInputLists(VanillaTypes.ITEM, List.of(choices));
            ingredients.setOutput(VanillaTypes.ITEM, recipe.output().copy());
        }
    }

    private record Category(IDrawable background) implements IRecipeCategory<Wrapper> {
        @Override
        public String getUid() {
            return UID;
        }

        @Override
        public String getTitle() {
            return new ItemStack(Content.CUTTER).getDisplayName();
        }

        @Override
        public String getModName() {
            return "ExtendedAE Plus";
        }

        @Override
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public void setRecipe(IRecipeLayout layout, Wrapper wrapper, IIngredients ingredients) {
            var items = layout.getItemStacks();
            items.init(0, true, 9, 8);
            items.init(1, false, 72, 8);
            items.set(ingredients);
        }
    }
}
