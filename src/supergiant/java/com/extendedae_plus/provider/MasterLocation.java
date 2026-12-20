package com.extendedae_plus.provider;

import ae2.api.parts.PartHelper;
import ae2.helpers.patternprovider.PatternProviderLogicHost;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

record MasterLocation(int dimension, BlockPos pos, EnumFacing side, boolean part) {
    MasterLocation(int dimension, BlockPos pos, EnumFacing side) {
        this(dimension, pos, side, side != null);
    }

    static MasterLocation read(NBTTagCompound tag, String key) {
        if (tag == null || !tag.hasKey(key, 10)) return null;
        NBTTagCompound data = tag.getCompoundTag(key);
        if (!data.hasKey("pos", 4) || !data.hasKey("dim", 3)) return null;
        return new MasterLocation(data.getInteger("dim"), BlockPos.fromLong(data.getLong("pos")),
                data.hasKey("side") ? EnumFacing.byIndex(data.getByte("side")) : null,
                data.hasKey("side") || data.getBoolean("centerPart"));
    }

    void write(NBTTagCompound tag, String key) {
        var data = new NBTTagCompound();
        data.setInteger("dim", dimension);
        data.setLong("pos", pos.toLong());
        if (side != null) data.setByte("side", (byte) side.getIndex());
        else if (part) data.setBoolean("centerPart", true);
        tag.setTag(key, data);
    }

    World loadedWorld() {
        World world = DimensionManager.getWorld(dimension);
        return world != null && world.isBlockLoaded(pos) ? world : null;
    }

    PatternProviderLogicHost resolve(World world) {
        if (world == null) return null;
        Object target = part ? PartHelper.getPart(world, pos, side) : world.getTileEntity(pos);
        return target instanceof PatternProviderLogicHost host && !(host instanceof MirrorTile) ? host : null;
    }

    String description() {
        return dimension + " / " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                + (part ? " / " + (side == null ? "center" : side.getName()) : "");
    }
}
