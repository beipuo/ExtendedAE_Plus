package com.extendedae_plus.wireless;

import ae2.api.upgrades.Upgrades;
import ae2.core.definitions.AEBlocks;
import ae2.core.definitions.AEParts;
import ae2.items.materials.UpgradeCardItem;
import com.extendedae_plus.Content;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.List;
import java.util.UUID;

public final class ChannelCard extends UpgradeCardItem {
    private static final String DATA = "extendedae_plus";

    public static void registerTargets() {
        for (Item machine : List.of(AEBlocks.INTERFACE.item(), AEBlocks.PATTERN_PROVIDER.item(),
                AEParts.INTERFACE.item(), AEParts.PATTERN_PROVIDER.item(), AEParts.IMPORT_BUS.item(),
                AEParts.EXPORT_BUS.item(), AEParts.STORAGE_BUS.item())) {
            Upgrades.add(Content.CHANNEL_CARD, machine, 1);
        }
    }

    static long frequency(ItemStack stack) {
        var data = stack.getSubCompound(DATA);
        return data == null ? 0 : Math.max(0, data.getLong("channel"));
    }

    static UUID owner(ItemStack stack, UUID fallback) {
        var data = stack.getSubCompound(DATA);
        return data != null && data.hasUniqueId("owner") ? data.getUniqueId("owner") : fallback;
    }

    static void set(ItemStack stack, long number, EntityPlayer player) {
        var data = stack.getOrCreateSubCompound(DATA);
        data.setLong("channel", number);
        data.setUniqueId("owner", player.getUniqueID());
        data.setString("name", player.getName());
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            long old = frequency(stack);
            long next = player.isSneaking() ? Math.max(0, old - 1) : old == Long.MAX_VALUE ? old : old + 1;
            stack.getOrCreateSubCompound(DATA).setLong("channel", next);
            player.sendStatusMessage(new TextComponentTranslation("gui.extendedae_plus.frequency", next), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, EntityPlayer player) {
        if (!player.isSneaking()) {
            return false;
        }
        if (!player.world.isRemote) {
            toggleOwner(player, stack);
        }
        return true;
    }

    public static void toggleOwner(EntityPlayer player, ItemStack stack) {
        var tag = stack.getOrCreateSubCompound(DATA);
        if (tag.hasUniqueId("owner")) {
            tag.removeTag("ownerMost");
            tag.removeTag("ownerLeast");
            tag.removeTag("name");
        } else {
            set(stack, frequency(stack), player);
        }
        player.sendStatusMessage(new TextComponentTranslation("gui.extendedae_plus.owner", tag.getString("name")), true);
        player.inventory.markDirty();
    }

    @Override
    protected void addCheckedInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flags) {
        super.addCheckedInformation(stack, world, lines, flags);
        lines.add(new TextComponentTranslation("gui.extendedae_plus.frequency", frequency(stack)).getFormattedText());
        var data = stack.getSubCompound(DATA);
        if (data != null && data.hasUniqueId("owner")) {
            lines.add(new TextComponentTranslation("gui.extendedae_plus.owner", data.getString("name")).getFormattedText());
        }
        lines.add(new TextComponentTranslation("gui.extendedae_plus.card_help").getFormattedText());
    }
}
