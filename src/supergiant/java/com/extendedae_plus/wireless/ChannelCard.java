package com.extendedae_plus.wireless;

import com.extendedae_plus.Content;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class ChannelCard extends Item {
    private static final String KEY = "eaepRadioBinding";

    public ChannelCard() {
        setMaxStackSize(1);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing side, float x, float y, float z) {
        // The server binds in onItemUseFirst. Consume the client click after the block packet
        // has been sent so it cannot also toggle auto-connect as an air click.
        return player.isSneaking() && world.getTileEntity(pos) instanceof RadioTile
                ? EnumActionResult.SUCCESS : EnumActionResult.PASS;
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side,
                                          float x, float y, float z, EnumHand hand) {
        if (!player.isSneaking() || (world.getBlockState(pos).getBlock() != Content.RADIO && world.getBlockState(pos).getBlock() != Content.LABELED_RADIO)) {
            return EnumActionResult.PASS;
        }
        if (world.isRemote) return EnumActionResult.PASS;
        ItemStack stack = player.getHeldItem(hand);
        if (!(world.getTileEntity(pos) instanceof RadioTile radio) || player.isSpectator()
                || !radio.mayConfigure(player) || !player.canPlayerEdit(pos, side, stack)) {
            message(player, "denied");
            return EnumActionResult.FAIL;
        }
        var data = stack.getOrCreateSubCompound(KEY);
        data.setUniqueId("radio", radio.id());
        radio.saveChanges();
        data.setInteger("dimension", world.provider.getDimension());
        data.setLong("pos", pos.toLong());
        data.setBoolean("enabled", true);
        player.inventory.markDirty();
        message(player, "bound");
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        var data = stack.getSubCompound(KEY);
        if (!player.isSneaking() || data == null) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!world.isRemote) {
            boolean enabled = !data.getBoolean("enabled");
            data.setBoolean("enabled", enabled);
            player.inventory.markDirty();
            message(player, enabled ? "on" : "off");
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public boolean hasEffect(ItemStack stack) {
        var data = stack.getSubCompound(KEY);
        return data != null && data.hasUniqueId("radio");
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
        var data = stack.getSubCompound(KEY);
        if (data != null && data.hasUniqueId("radio")) {
            var pos = BlockPos.fromLong(data.getLong("pos"));
            lines.add(new TextComponentTranslation("eaep.card.target", data.getInteger("dimension"),
                    pos.getX(), pos.getY(), pos.getZ()).getFormattedText());
            lines.add(new TextComponentTranslation(data.getBoolean("enabled") ? "eaep.card.on" : "eaep.card.off")
                    .getFormattedText());
            lines.add(new TextComponentTranslation("eaep.card.toggle").getFormattedText());
        }
        lines.add(new TextComponentTranslation("eaep.card.bind").getFormattedText());
    }

    static void message(EntityPlayer player, String key) {
        player.sendStatusMessage(new TextComponentTranslation("eaep.card." + key), true);
    }

    private static UUID target(ItemStack stack) {
        if (stack.getItem() != Content.CHANNEL_CARD) return null;
        var data = stack.getSubCompound(KEY);
        return data != null && data.getBoolean("enabled") && data.hasUniqueId("radio")
                ? data.getUniqueId("radio") : null;
    }

    static UUID select(EntityPlayer player) {
        UUID chosen = target(player.getHeldItemMainhand());
        if (chosen != null) return chosen;
        chosen = target(player.getHeldItemOffhand());
        if (chosen != null) return chosen;
        var targets = new HashSet<UUID>();
        for (ItemStack stack : player.inventory.mainInventory) {
            UUID id = target(stack);
            if (id != null) targets.add(id);
        }
        EnderStorageCards.collect(player, stack -> {
            UUID id = target(stack);
            if (id != null) targets.add(id);
        });
        if (targets.size() > 1) {
            message(player, "conflict");
            return null;
        }
        return targets.isEmpty() ? null : targets.iterator().next();
    }
}
