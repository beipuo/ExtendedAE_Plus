package com.extendedae_plus.cutter;

import ae2.core.definitions.AEBlocks;
import ae2.core.definitions.AEItems;
import com.extendedae_plus.Content;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.OreIngredient;

import java.util.ArrayList;
import java.util.List;

public final class CuttingRecipes {
    private static final List<Recipe> RECIPES = new ArrayList<>();

    private CuttingRecipes() {}

    public static void register() {
        RECIPES.clear();
        add(Ingredient.fromStacks(AEBlocks.QUARTZ_BLOCK.stack()), 1, AEItems.CALCULATION_PROCESSOR_PRINT.item(), 4);
        add(Ingredient.fromStacks(AEBlocks.ENTRO_BLOCK.stack()), 1, AEItems.CONCURRENT_PROCESSOR_PRINT.item(), 4);
        add(block("blockDiamond", new ItemStack(Blocks.DIAMOND_BLOCK)), 1, AEItems.ENGINEERING_PROCESSOR_PRINT.item(), 9);
        add(block("blockGold", new ItemStack(Blocks.GOLD_BLOCK)), 1, AEItems.LOGIC_PROCESSOR_PRINT.item(), 9);
        if (!OreDictionary.getOres("blockSilicon").isEmpty()) {
            add(new OreIngredient("blockSilicon"), 1, AEItems.SILICON_PRINT.item(), 9);
        }
        Item print = item("appflux:printed_energy_processor");
        Item block = item("appflux:charged_redstone_block");
        if (print != null && block != null) {
            add(Ingredient.fromItems(block), 1, print, 9);
        }
        if (print != null && Content.CHARGED_REDSTONE != null) {
            add(Ingredient.fromStacks(new ItemStack(Content.CHARGED_REDSTONE)), 1, print, 9);
        }
    }

    private static Item item(String name) {
        ResourceLocation id = new ResourceLocation(name);
        return ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : null;
    }

    private static Ingredient block(String oreName, ItemStack fallback) {
        return OreDictionary.getOres(oreName).isEmpty() ? Ingredient.fromStacks(fallback) : new OreIngredient(oreName);
    }

    private static void add(Ingredient input, int amount, Item output, int count) {
        RECIPES.add(new Recipe(input, amount, new ItemStack(output, count), count * 2000));
    }

    public static List<Recipe> all() {
        return List.copyOf(RECIPES);
    }

    public static Recipe find(ItemStack input) {
        if (!input.isEmpty()) {
            for (Recipe recipe : RECIPES) {
                if (recipe.input.test(input)) {
                    return recipe;
                }
            }
        }
        return null;
    }

    public record Recipe(Ingredient input, int amount, ItemStack output, int energy) {
        public int parallelism(ItemStack offered, ItemStack stored, int limit) {
            if (!stored.isEmpty() && !ItemStack.areItemsEqual(stored, output)) {
                return 0;
            }
            if (!stored.isEmpty() && !ItemStack.areItemStackTagsEqual(stored, output)) {
                return 0;
            }
            int capacity = Math.min(output.getMaxStackSize(), 64) - stored.getCount();
            return Math.min(limit, Math.min(offered.getCount() / amount, capacity / output.getCount()));
        }
    }
}
