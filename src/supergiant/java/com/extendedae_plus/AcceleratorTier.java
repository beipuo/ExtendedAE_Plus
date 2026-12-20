package com.extendedae_plus;

import ae2.api.crafting.cpu.CraftingUnitVisualDefinition;
import ae2.api.crafting.cpu.CraftingUnitVisualKind;
import ae2.api.crafting.cpu.ICraftingUnitDefinition;
import ae2.block.crafting.CraftingUnitType;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public enum AcceleratorTier implements ICraftingUnitDefinition {
    X4(4), X16(16), X64(64), X256(256), X1024(1024);

    private final int threads;
    private final ResourceLocation id;
    private final CraftingUnitVisualDefinition visual;

    AcceleratorTier(int threads) {
        this.threads = threads;
        id = ExtendedAEPlus.id(threads + "x_crafting_accelerator");
        String model = threads + "x_accelerator";
        visual = CraftingUnitVisualDefinition.builder(CraftingUnitVisualKind.LIGHT,
                        texture(model), texture(model + "_formed_v2"))
                .ringTextures(texture("ring_corner"), texture("ring_side_hor"), texture("ring_side_ver"))
                .baseTexture(texture("light_base"))
                .lightTexture(texture(model + "_light"))
                .build();
    }

    private static ResourceLocation texture(String name) {
        return ExtendedAEPlus.id("block/crafting/" + name);
    }

    @Override public ResourceLocation id() { return id; }
    @Override public long storageBytes() { return 0; }
    @Override public int acceleratorThreads() { return threads; }
    @Override public Item getItemRepresentation() { return ForgeRegistries.ITEMS.getValue(id); }
    @Override public CraftingUnitVisualDefinition getVisualDefinition() { return visual; }
    @Override public ResourceLocation getFamilyId() { return CraftingUnitType.ACCELERATOR.getFamilyId(); }
}
