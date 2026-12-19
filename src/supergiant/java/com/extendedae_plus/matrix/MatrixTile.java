package com.extendedae_plus.matrix;

import ae2.api.crafting.IAssemblerPattern;
import ae2.api.crafting.IPatternDetails;
import ae2.api.implementations.blockentities.PatternContainerGroup;
import ae2.api.networking.IGridNode;
import ae2.api.networking.ticking.TickRateModulation;
import ae2.api.orientation.BlockOrientation;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.KeyCounter;
import ae2.tile.ServerTickingTile;
import ae2.tile.crafting.TileMolecularAssembler;
import com.extendedae_plus.Content;
import com.extendedae_plus.upload.UploadRouting;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import com.extendedae_plus.ExtendedAEPlus;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class MatrixTile extends TileMolecularAssembler implements ServerTickingTile, UploadRouting.Matrix {
    private MatrixStructure structure;
    private BlockPos ultimateOrigin;
    private long observedRevision = Long.MIN_VALUE;

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.MATRIX_PARTS.get(MatrixStructure.Part.WALL));
    }

    @Override
    public Set<EnumFacing> getGridConnectableSides(BlockOrientation orientation) {
        return surfaceSides(pos);
    }

    EnumSet<EnumFacing> surfaceSides(BlockPos member) {
        var sides = EnumSet.noneOf(EnumFacing.class);
        if (structure == null || !MatrixStructure.inside(member, structure.min(), structure.max())
                || MatrixStructure.partAt(world, member) == null) return sides;
        for (EnumFacing face : EnumFacing.VALUES) {
            BlockPos adjacent = member.offset(face);
            if (!MatrixStructure.inside(adjacent, structure.min(), structure.max())) sides.add(face);
        }
        return sides;
    }

    void form(MatrixStructure found, boolean ultimate) {
        ultimateOrigin = ultimate ? found.min() : null;
        updateStructure(found);
        observedRevision = MatrixBlock.revision(world);
        saveChanges();
    }

    private void updateStructure(MatrixStructure found) {
        if (java.util.Objects.equals(structure, found)) return;
        structure = found;
        if (found != null) ((MatrixInventoryAccess) (Object) this).eaep$ensurePatternCapacity(found.patternSlots());
        onGridConnectableSidesChanged();
        onChangeInventory(getPatternInventory(), 0);
        if (found != null) MatrixBlock.enableExistingPorts(this, found);
    }

    @Override
    public void onReady() {
        refreshStructure();
        super.onReady();
    }

    private void refreshStructure() {
        if (world == null || world.isRemote || observedRevision == MatrixBlock.revision(world)) return;
        observedRevision = MatrixBlock.revision(world);
        MatrixStructure found = ultimateOrigin == null ? MatrixStructure.find(world, pos)
                : UltimateBlueprint.get().matchAt(world, ultimateOrigin);
        if (found != null && MatrixBlock.findController(world, found, pos) != null) found = null;
        updateStructure(found);
    }

    @Override
    public void serverTick() {
        refreshStructure();
    }

    @Override
    public int getActivePatternSlots() {
        return structure == null ? 0 : structure.patternSlots();
    }

    public int parallel() {
        return structure == null ? 0 : structure.parallel();
    }

    public int speedPerTick() {
        return structure == null ? 1 : 100 / structure.ticksPerCraft() + (100 % structure.ticksPerCraft() == 0 ? 0 : 1);
    }

    @Override
    public List<IAssemblerPattern> getAvailablePatterns() {
        return structure == null ? List.of() : super.getAvailablePatterns();
    }

    @Override
    public boolean isVisibleInTerminal() {
        return structure != null && super.isVisibleInTerminal();
    }

    @Override
    public boolean hasUploadCore() {
        return current() && structure.upload();
    }

    @Override
    public boolean canMergePatternPush(IPatternDetails pattern) {
        return current() && super.canMergePatternPush(pattern);
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, int multiplier) {
        return current() && super.pushPattern(pattern, inputs, multiplier);
    }

    @Override
    public boolean isBusy() {
        return !current() || super.isBusy();
    }

    private boolean current() {
        return structure != null && observedRevision == MatrixBlock.revision(world);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int elapsed) {
        // Refresh on the tile tick. Do not alter grid topology inside the grid tick manager.
        return current() ? super.tickingRequest(node, elapsed) : TickRateModulation.IDLE;
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        return new PatternContainerGroup(AEItemKey.of(getItemFromTile()),
                hasCustomName() ? new TextComponentString(getCustomName()) : new TextComponentTranslation("eaep.matrix.name"),
                List.of());
    }

    @Override
    public void openTerminalPatternContainerGui(EntityPlayer player) {
        refreshStructure();
        if (structure != null && player.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY)) {
            player.openGui(ExtendedAEPlus.instance, 0, world, pos.getX(), pos.getY(), pos.getZ());
        }
    }

    boolean canUseMenu(EntityPlayer player) {
        if (structure == null || !current() || isInvalid() || player.world != world
                || world.getTileEntity(pos) != this || !player.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY)) {
            return false;
        }
        double x = Math.clamp(player.posX, (double) structure.min().getX(), structure.max().getX() + 1.0);
        double y = Math.clamp(player.posY, (double) structure.min().getY(), structure.max().getY() + 1.0);
        double z = Math.clamp(player.posZ, (double) structure.min().getZ(), structure.max().getZ() + 1.0);
        return player.getDistanceSq(x, y, z) <= 64;
    }

    @Override
    public void loadTag(NBTTagCompound data) {
        if (data.hasKey("eaepUltimateOrigin", 4)) ultimateOrigin = BlockPos.fromLong(data.getLong("eaepUltimateOrigin"));
        int capacity = Math.clamp(data.getInteger("eaepPatternCapacity"), 0, MatrixStructure.MAX_PATTERN_SLOTS);
        ((MatrixInventoryAccess) (Object) this).eaep$ensurePatternCapacity(capacity);
        super.loadTag(data);
    }

    @Override
    public void saveAdditional(NBTTagCompound data) {
        super.saveAdditional(data);
        data.setInteger("eaepPatternCapacity", getPatternInventory().size());
        if (ultimateOrigin != null) data.setLong("eaepUltimateOrigin", ultimateOrigin.toLong());
    }
}
