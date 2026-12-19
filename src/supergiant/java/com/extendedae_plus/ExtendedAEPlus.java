package com.extendedae_plus;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import ae2.api.upgrades.Upgrades;
import ae2.api.storage.StorageCells;
import com.extendedae_plus.storage.InfinityCell;
import com.extendedae_plus.upload.RecipeAliases;
import ae2.core.definitions.AEItems;
import net.minecraft.item.Item;
import com.extendedae_plus.menu.DeviceGuiHandler;
import com.extendedae_plus.menu.MenuNetwork;
import com.extendedae_plus.cutter.CuttingRecipes;
import ae2.api.networking.GridServices;
import com.extendedae_plus.wireless.ChannelCard;
import com.extendedae_plus.wireless.WirelessService;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;

@Mod(modid = ExtendedAEPlus.ID, name = "ExtendedAE Plus", useMetadata = true,
        acceptedMinecraftVersions = "[1.12.2]", dependencies = "required-after:ae2")
public final class ExtendedAEPlus {
    public static final String ID = "extendedae_plus";

    @Mod.Instance(ID)
    public static ExtendedAEPlus instance;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MenuNetwork.register();
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new DeviceGuiHandler());
        Upgrades.add(AEItems.SPEED_CARD.item(), Item.getItemFromBlock(Content.CUTTER), 4);
        Upgrades.add(AEItems.SPEED_CARD.item(), Item.getItemFromBlock(Content.SUPER_CUTTER), 4);
        Upgrades.add(AEItems.SPEED_CARD.item(), Item.getItemFromBlock(Content.SUPER_CRYSTAL_ASSEMBLER), 4);
        CuttingRecipes.register();
        RecipeAliases.load();
        ChannelCard.registerTargets();
        StorageCells.addCellHandler((InfinityCell) Content.INFINITY_CELL);
        Upgrades.add(AEItems.FUZZY_CARD.item(), Content.INFINITY_CELL, 1);
        Upgrades.add(AEItems.INVERTER_CARD.item(), Content.INFINITY_CELL, 1);
        GridServices.register(WirelessService.class, WirelessService.class);
    }

    @Mod.EventHandler
    public void stopped(FMLServerStoppedEvent event) {
        WirelessService.clear();
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}
