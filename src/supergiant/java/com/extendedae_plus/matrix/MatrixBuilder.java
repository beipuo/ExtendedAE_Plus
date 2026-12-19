package com.extendedae_plus.matrix;

import ae2.api.config.Actionable;
import ae2.api.networking.security.IActionSource;
import ae2.api.stacks.AEItemKey;
import ae2.api.storage.MEStorage;
import ae2.tile.misc.TileInterface;
import com.extendedae_plus.Content;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

public final class MatrixBuilder extends Item {
    private static final String DATA = "matrixBuilder";
    private static final String ORIGIN = "origin";
    private static final String INTERFACE = "interface";
    private static final int MAX_DISTANCE = 32;

    public MatrixBuilder() {
        setMaxStackSize(1);
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos clicked, EnumFacing side,
                                           float hitX, float hitY, float hitZ, EnumHand hand) {
        if (player.isSpectator()) return EnumActionResult.FAIL;
        if (world.isRemote) return EnumActionResult.PASS;
        var stack = player.getHeldItem(hand);
        var data = stack.getOrCreateSubCompound(DATA);
        if (player.isSneaking() && world.getTileEntity(clicked) instanceof TileInterface) {
            if (!world.isBlockModifiable(player, clicked) || !player.canPlayerEdit(clicked, side, stack)) {
                return EnumActionResult.FAIL;
            }
            remember(data, INTERFACE, player.dimension, clicked);
            return finish(player, "bound", clicked.getX(), clicked.getY(), clicked.getZ());
        }

        BlockPos origin = recall(data, ORIGIN, player.dimension);
        if (origin == null || player.isSneaking()) {
            origin = clicked.offset(side);
            remember(data, ORIGIN, player.dimension, origin);
            return finish(player, "selected", origin.getX(), origin.getY(), origin.getZ());
        }
        if (player.getDistanceSqToCenter(origin) > MAX_DISTANCE * MAX_DISTANCE) return finish(player, "distant");
        if (place(player, world, origin, side, hand, stack, data)) {
            data.removeTag(ORIGIN);
            player.inventory.markDirty();
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        var stack = player.getHeldItem(hand);
        if (!player.isSneaking()) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!world.isRemote) {
            var data = stack.getSubCompound(DATA);
            if (data != null && data.hasKey(ORIGIN)) {
                data.removeTag(ORIGIN);
                finish(player, "cleared");
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    private static boolean place(EntityPlayer player, World world, BlockPos origin, EnumFacing side, EnumHand hand,
                                 ItemStack stack, NBTTagCompound data) {
        if (world.captureBlockSnapshots || world.restoringBlockSnapshots || !world.capturedBlockSnapshots.isEmpty()) {
            finish(player, "cancelled");
            return false;
        }
        var blueprint = UltimateBlueprint.get();
        var counts = new EnumMap<MatrixStructure.Part, Integer>(MatrixStructure.Part.class);
        for (var entry : blueprint.parts().entrySet()) {
            BlockPos pos = origin.add(entry.getKey());
            IBlockState state = Content.MATRIX_PARTS.get(entry.getValue()).getDefaultState();
            if (!mayPlace(player, world, pos, side, stack, state)) {
                finish(player, "blocked", pos.getX(), pos.getY(), pos.getZ());
                return false;
            }
            counts.merge(entry.getValue(), 1, Integer::sum);
        }
        MEStorage storage = null;
        var source = IActionSource.ofPlayer(player);
        var extracted = new ArrayList<Material>();
        if (!player.capabilities.isCreativeMode) {
            BlockPos bound = recall(data, INTERFACE, player.dimension);
            if (bound == null || !world.isBlockLoaded(bound)
                    || !(world.getTileEntity(bound) instanceof TileInterface iface)
                    || !iface.getMainNode().isActive() || iface.getMainNode().getGrid() == null) {
                finish(player, "unavailable");
                return false;
            }
            storage = iface.getMainNode().getGrid().getStorageService().getInventory();
            var requirements = new ArrayList<Material>();
            for (var entry : counts.entrySet()) {
                ItemStack material = new ItemStack(Content.MATRIX_PARTS.get(entry.getKey()));
                AEItemKey key = AEItemKey.of(material);
                int amount = entry.getValue();
                long available = storage.extract(key, amount, Actionable.SIMULATE, source);
                if (available < amount) {
                    finish(player, "missing", amount - available, material.getTextComponent());
                    return false;
                }
                requirements.add(new Material(key, amount));
            }
            for (var material : requirements) {
                long amount = storage.extract(material.key(), material.amount(), Actionable.MODULATE, source);
                if (amount > 0) extracted.add(new Material(material.key(), amount));
                if (amount != material.amount()) {
                    refund(player, storage, source, extracted);
                    finish(player, "changed");
                    return false;
                }
            }
        }

        var snapshots = new ArrayList<BlockSnapshot>();
        boolean successful = false;
        try {
            world.captureBlockSnapshots = true;
            try {
                for (var entry : blueprint.parts().entrySet()) {
                    BlockPos pos = origin.add(entry.getKey());
                    IBlockState state = Content.MATRIX_PARTS.get(entry.getValue()).getDefaultState();
                    if (!mayPlace(player, world, pos, side, stack, state) || !world.setBlockState(pos, state, 3)) return false;
                }
            } finally {
                world.captureBlockSnapshots = false;
                snapshots.addAll(world.capturedBlockSnapshots);
                world.capturedBlockSnapshots.clear();
            }
            if (ForgeEventFactory.onPlayerMultiBlockPlace(player, snapshots, side, hand).isCanceled()) {
                return false;
            }
            MatrixStructure structure = blueprint.matchAt(world, origin);
            if (structure == null || MatrixBlock.form(world, structure, origin, true, player, stack) == null) return false;
            successful = true;
            for (var snapshot : snapshots) {
                BlockPos pos = snapshot.getPos();
                IBlockState current = world.getBlockState(pos);
                world.markAndNotifyBlock(pos, world.getChunk(pos), snapshot.getReplacedBlock(), current, 3);
            }
            finish(player, "built");
            return true;
        } finally {
            if (!successful) {
                world.restoringBlockSnapshots = true;
                try {
                    for (int index = snapshots.size() - 1; index >= 0; index--) snapshots.get(index).restore(true, false);
                } finally {
                    world.restoringBlockSnapshots = false;
                    if (storage != null) refund(player, storage, source, extracted);
                }
                finish(player, "cancelled");
            }
        }
    }

    private static boolean mayPlace(EntityPlayer player, World world, BlockPos pos, EnumFacing side, ItemStack stack,
                                    IBlockState state) {
        if (pos.getY() < 0 || pos.getY() >= world.getHeight() || !world.isBlockLoaded(pos)
                || !world.getWorldBorder().contains(pos) || !world.isBlockModifiable(player, pos)
                || !player.canPlayerEdit(pos, side, stack) || !world.isAirBlock(pos)) return false;
        var box = state.getCollisionBoundingBox(world, pos);
        return box == null || world.checkNoEntityCollision(box.offset(pos));
    }

    private static void refund(EntityPlayer player, MEStorage storage, IActionSource source, List<Material> materials) {
        for (var material : materials) {
            long remaining = material.amount() - storage.insert(material.key(), material.amount(), Actionable.MODULATE, source);
            while (remaining > 0) {
                int count = (int) Math.min(64, remaining);
                ItemStack stack = material.key().toStack(count);
                player.inventory.addItemStackToInventory(stack);
                if (!stack.isEmpty()) player.dropItem(stack, false);
                remaining -= count;
            }
        }
    }

    private static void remember(NBTTagCompound data, String key, int dimension, BlockPos pos) {
        var location = new NBTTagCompound();
        location.setInteger("dimension", dimension);
        location.setLong("position", pos.toLong());
        data.setTag(key, location);
    }

    private static BlockPos recall(NBTTagCompound data, String key, int dimension) {
        var location = data.getCompoundTag(key);
        return location.hasKey("position", 4) && location.getInteger("dimension") == dimension
                ? BlockPos.fromLong(location.getLong("position")) : null;
    }

    private static EnumActionResult finish(EntityPlayer player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("eaep.matrix.builder." + key, args), true);
        player.inventory.markDirty();
        return EnumActionResult.SUCCESS;
    }

    public static BlockPos previewOrigin(ItemStack stack, int dimension) {
        var data = stack.getItem() instanceof MatrixBuilder ? stack.getSubCompound(DATA) : null;
        return data == null ? null : recall(data, ORIGIN, dimension);
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<String> tooltip, ITooltipFlag flags) {
        for (String key : List.of("select_help", "network_help", "cancel_help")) {
            tooltip.add(new TextComponentTranslation("eaep.matrix.builder." + key).getFormattedText());
        }
    }

    private record Material(AEItemKey key, long amount) {}
}
