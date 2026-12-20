package com.extendedae_plus;

import com.extendedae_plus.cutter.CutterBlock;
import com.extendedae_plus.cutter.CutterTile;
import com.extendedae_plus.provider.BindingTool;
import com.extendedae_plus.provider.ControllerTile;
import com.extendedae_plus.provider.MirrorBlock;
import com.extendedae_plus.provider.MirrorTile;
import com.extendedae_plus.storage.TagInterfaceTile;
import com.extendedae_plus.storage.InfinityCell;
import com.extendedae_plus.wireless.LabeledRadioTile;
import com.extendedae_plus.wireless.ChannelCard;
import com.extendedae_plus.wireless.RadioBlock;
import com.extendedae_plus.wireless.RadioTile;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID)
public final class Content {
    private static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Item> ITEMS = new ArrayList<>();
    private static final CreativeTabs TAB = new CreativeTabs(ExtendedAEPlus.ID) {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(CUTTER);
        }
    };

    public static final Block CUTTER = block("circuit_cutter", new CutterBlock(CutterTile.class));
    public static final Block TAG_INTERFACE = block("tag_inventory_me_interface", new DeviceBlock<>(TagInterfaceTile.class));
    public static final Block RADIO = block("wireless_transceiver", new RadioBlock<>(RadioTile.class));
    public static final Block LABELED_RADIO = block("labeled_wireless_transceiver", new RadioBlock<>(LabeledRadioTile.class));
    public static final Item CHANNEL_CARD = item("channel_card", new ChannelCard());
    public static final Block MIRROR = block("mirror_pattern_provider", new MirrorBlock());
    public static final Block CONTROLLER = block("network_pattern_controller", new DeviceBlock.NonFull<>(ControllerTile.class, net.minecraft.util.BlockRenderLayer.CUTOUT));
    public static final Item BINDING_TOOL = item("mirror_pattern_binding_tool", new BindingTool());
    public static final Item OBLIVION = item("oblivion_singularity", new Item());
    public static final Item INFINITY_CORE = item("infinity_core", new Item());
    public static final Item INFINITY_CELL = item("infinity_biginteger_cell", new InfinityCell());
    public static final Block SILICON_BLOCK = block("silicon_block", new Block(Material.IRON).setHardness(3));
    public static final Block CHARGED_REDSTONE = Loader.isModLoaded("appflux")
            ? block("charged_redstone_block", new Block(Material.IRON).setHardness(3)) : null;

    static {
        for (var tier : AcceleratorTier.values()) {
            block(tier.id().getPath(), new ae2.block.crafting.CraftingUnitBlock(tier));
        }
        for (String doll : List.of("c-h716", "fish_dan_", "_leng", "xbai")) {
            block(doll, new DollBlock());
        }
    }

    private Content() {}

    private static Block block(String name, Block block) {
        block.setRegistryName(ExtendedAEPlus.id(name));
        block.setTranslationKey(ExtendedAEPlus.ID + "." + name);
        block.setCreativeTab(TAB);
        BLOCKS.add(block);
        return block;
    }

    private static Item item(String name, Item item) {
        item.setRegistryName(ExtendedAEPlus.id(name));
        item.setTranslationKey(ExtendedAEPlus.ID + "." + name);
        item.setCreativeTab(TAB);
        ITEMS.add(item);
        return item;
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        for (var tier : AcceleratorTier.values()) {
            ae2.core.registries.CraftingUnitRegistry.getInstance().register(tier);
        }
        BLOCKS.forEach(event.getRegistry()::register);
        registerTile(CUTTER, CutterTile.class);
        registerTile(TAG_INTERFACE, TagInterfaceTile.class);
        registerTile(RADIO, RadioTile.class);
        registerTile(LABELED_RADIO, LabeledRadioTile.class);
        registerTile(MIRROR, MirrorTile.class);
        registerTile(CONTROLLER, ControllerTile.class);
    }

    private static void registerTile(Block block, Class<? extends TileEntity> tile) {
        GameRegistry.registerTileEntity(tile, block.getRegistryName());
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (Block block : BLOCKS) {
            ITEMS.add(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        }
        ITEMS.forEach(event.getRegistry()::register);
        OreDictionary.registerOre("blockSilicon", SILICON_BLOCK);
    }

    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        if (CHARGED_REDSTONE != null) {
            Item charged = ForgeRegistries.ITEMS.getValue(new ResourceLocation("appflux:charged_redstone"));
            if (charged != null && charged != net.minecraft.init.Items.AIR) {
                event.getRegistry().register(new ShapedOreRecipe(null, CHARGED_REDSTONE, "###", "###", "###",
                        '#', charged).setRegistryName(ExtendedAEPlus.id("charged_redstone_block")));
                event.getRegistry().register(new ShapelessOreRecipe(null, new ItemStack(charged, 9), CHARGED_REDSTONE)
                        .setRegistryName(ExtendedAEPlus.id("charged_redstone")));
            }
        }
    }
}
