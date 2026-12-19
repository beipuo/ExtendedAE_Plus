package com.extendedae_plus.wireless;

import com.extendedae_plus.Content;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Consumer;

/** Optional, read-only integration with Ender Utilities 0.7.15. */
final class EnderStorageCards {
    private static final String BASE = "fi.dy.masa.enderutilities.";
    private static final Api API = load();

    private EnderStorageCards() {}

    private record Api(Class<?> modular, Class<?> part, Method type, Method access) {
        boolean accessible(ItemStack stack, UUID player) throws ReflectiveOperationException {
            return Boolean.TRUE.equals(access.invoke(null, stack, player));
        }
    }

    private static Api load() {
        if (!Loader.isModLoaded("enderutilities")) return null;
        try {
            var part = Class.forName(BASE + "item.part.ItemEnderPart");
            return new Api(Class.forName(BASE + "item.base.ItemInventoryModular"), part,
                    part.getMethod("getModuleType", ItemStack.class),
                    Class.forName(BASE + "util.nbt.OwnerData").getMethod("canAccessItem", ItemStack.class, UUID.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            LogManager.getLogger("ExtendedAE_Plus").warn("Cannot read Ender Utilities memory cards", e);
            return null;
        }
    }

    static void collect(EntityPlayer player, Consumer<ItemStack> accept) {
        if (API == null) return;
        for (var stack : player.inventory.mainInventory) inspect(stack, player.getUniqueID(), accept);
        inspect(player.getHeldItemOffhand(), player.getUniqueID(), accept);
    }

    private static void inspect(ItemStack stack, UUID player, Consumer<ItemStack> accept) {
        if (stack.isEmpty() || !stack.hasTagCompound()) return;
        try {
            if (API.part.isInstance(stack.getItem())) {
                readCard(stack, player, accept);
            } else if (API.modular.isInstance(stack.getItem()) && API.accessible(stack, player)) {
                // Modules and their contents each use their own Items list.
                var modules = stack.getTagCompound().getTagList("Items", 10);
                for (int i = 0; i < modules.tagCount(); i++) {
                    readCard(new ItemStack(modules.getCompoundTagAt(i).copy()), player, accept);
                }
            }
        } catch (ReflectiveOperationException e) {
            LogManager.getLogger("ExtendedAE_Plus").warn("Skipping inaccessible Ender Utilities inventory", e);
        }
    }

    private static void readCard(ItemStack card, UUID player, Consumer<ItemStack> accept)
            throws ReflectiveOperationException {
        if (card.isEmpty() || !card.hasTagCompound() || !API.part.isInstance(card.getItem())
                || !(API.type.invoke(card.getItem(), card) instanceof Enum<?> type)
                || !"TYPE_MEMORY_CARD_ITEMS".equals(type.name()) || !API.accessible(card, player)) return;
        var items = card.getTagCompound().getTagList("Items", 10);
        String id = Content.CHANNEL_CARD.getRegistryName().toString();
        for (int i = 0; i < items.tagCount(); i++) {
            var entry = items.getCompoundTagAt(i);
            if (id.equals(entry.getString("id")) && entry.getByte("Count") > 0) {
                accept.accept(new ItemStack(entry.copy()));
            }
        }
    }
}
