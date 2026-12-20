package com.extendedae_plus.provider;

import ae2.api.parts.IPartHost;
import ae2.core.gui.locator.PartLocator;
import ae2.helpers.patternprovider.PatternProviderLogicHost;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.List;

public final class BindingTool extends Item {
    private static final String DATA = "extendedae_plus";

    public BindingTool() {
        setMaxStackSize(1);
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing face,
                                            float x, float y, float z, EnumHand hand) {
        var tile = world.getTileEntity(pos);
        ItemStack stack = player.getHeldItem(hand);
        if (player.isSpectator() || !player.canPlayerEdit(pos, face, stack)) return EnumActionResult.FAIL;
        if (tile instanceof MirrorTile mirror) {
            if (!world.isRemote) {
                var data = stack.getOrCreateSubCompound(DATA);
                var selected = MasterLocation.read(data, "master");
                if (!player.isSneaking() && mirror.bound()) {
                    mirror.unbind();
                    mirror.showStatus(player);
                } else if (selected == null) {
                    message(player, "missing");
                } else if (player.isSneaking()) {
                    var start = MasterLocation.read(data, "corner");
                    if (start == null || start.dimension() != player.dimension) {
                        new MasterLocation(player.dimension, pos, null).write(data, "corner");
                        message(player, "corner", pos.getX(), pos.getY(), pos.getZ());
                    } else {
                        data.removeTag("corner");
                        bindRange(player, selected, start.pos(), pos, stack);
                    }
                } else if (mirror.bind(selected)) mirror.showStatus(player);
                else message(player, "failed");
                player.inventory.markDirty();
            }
            return EnumActionResult.SUCCESS;
        }
        if (!player.isSneaking()) return EnumActionResult.PASS;
        EnumFacing side = null;
        if (tile instanceof IPartHost cable) {
            var hit = cable.selectPartLocal(new Vec3d(x, y, z));
            if (!(hit.part() instanceof PatternProviderLogicHost host) || host.isReadOnly()
                    || !new PartLocator(pos, hit.side()).stillHosts(player, hit.part())) return EnumActionResult.PASS;
            side = hit.side();
        } else if (!(tile instanceof PatternProviderLogicHost host) || host.isReadOnly()) return EnumActionResult.PASS;
        if (!world.isRemote) {
            var selected = new MasterLocation(player.dimension, pos, side, tile instanceof IPartHost);
            var data = stack.getOrCreateSubCompound(DATA);
            selected.write(data, "master");
            data.removeTag("corner");
            player.inventory.markDirty();
            message(player, "selected", selected.description());
        }
        return EnumActionResult.SUCCESS;
    }

    private static void bindRange(EntityPlayer player, MasterLocation master, BlockPos start, BlockPos end, ItemStack stack) {
        int bound = 0;
        int failed = 0;
        // Iterate loaded block entities so two distant corners cannot trigger a world-sized scan.
        var world = player.world;
        var min = new BlockPos(Math.min(start.getX(), end.getX()), Math.min(start.getY(), end.getY()), Math.min(start.getZ(), end.getZ()));
        var max = new BlockPos(Math.max(start.getX(), end.getX()), Math.max(start.getY(), end.getY()), Math.max(start.getZ(), end.getZ()));
        for (var entry : List.copyOf(world.loadedTileEntityList)) {
            if (!(entry instanceof MirrorTile mirror) || mirror.isInvalid()) continue;
            BlockPos pos = mirror.getPos();
            if (pos.getX() < min.getX() || pos.getY() < min.getY() || pos.getZ() < min.getZ()
                    || pos.getX() > max.getX() || pos.getY() > max.getY() || pos.getZ() > max.getZ()) continue;
            if (world.isBlockModifiable(player, pos) && player.canPlayerEdit(pos, EnumFacing.UP, stack) && mirror.bind(master)) bound++;
            else failed++;
        }
        message(player, "range", bound, failed);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.isSneaking()) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!world.isRemote) {
            stack.removeSubCompound(DATA);
            player.inventory.markDirty();
            message(player, "cleared");
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    private static void message(EntityPlayer player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("eaep.mirror." + key, args), true);
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flags) {
        for (String key : List.of("select_help", "bind_help", "range_help", "clear_help")) {
            lines.add(new TextComponentTranslation("eaep.mirror." + key).getFormattedText());
        }
        var master = MasterLocation.read(stack.getSubCompound(DATA), "master");
        if (master != null) lines.add(new TextComponentTranslation("eaep.mirror.selected", master.description()).getFormattedText());
    }
}
