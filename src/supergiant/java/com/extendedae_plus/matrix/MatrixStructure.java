package com.extendedae_plus.matrix;

import com.extendedae_plus.ExtendedAEPlus;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public record MatrixStructure(BlockPos min, BlockPos max, int parallel, int patternSlots,
                              int ticksPerCraft, boolean upload) {
    private static final int MAX_PARTS = 4096;
    public static final int MAX_PATTERN_SLOTS = MAX_PARTS * 72;
    private static final int[] CRAFT_TICKS = {20, 10, 5, 3, 2, 1};

    public enum Part {
        FRAME("super_assembler_matrix_frame"),
        WALL("super_assembler_matrix_wall"),
        GLASS("assembler_matrix_glass"),
        HYBRID("assembler_matrix_hybrid_plus"),
        CRAFTER("assembler_matrix_crafter_plus"),
        PATTERN("assembler_matrix_pattern_plus"),
        SPEED("assembler_matrix_speed_plus"),
        UPLOAD("assembler_matrix_upload_core");

        public final ResourceLocation id;

        Part(String name) {
            id = ExtendedAEPlus.id(name);
        }

        static Part of(ResourceLocation id) {
            for (Part part : values()) {
                if (part.id.equals(id)) return part;
            }
            return null;
        }
    }

    public static MatrixStructure find(World world, BlockPos start) {
        if (partAt(world, start) == null) return null;
        var pending = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var parts = new HashSet<BlockPos>();
        pending.add(start.toImmutable());
        seen.add(start.toImmutable());
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            if (!world.isBlockLoaded(pos)) return null;
            if (partAt(world, pos) == null) continue;
            parts.add(pos);
            if (parts.size() > MAX_PARTS) return null;
            for (EnumFacing side : EnumFacing.VALUES) {
                BlockPos next = pos.offset(side);
                if (next.getY() >= 0 && next.getY() < world.getHeight() && seen.add(next)) pending.addLast(next);
            }
        }
        return validate(world, parts);
    }

    private static MatrixStructure validate(World world, Set<BlockPos> parts) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : parts) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        int xSize = maxX - minX + 1, ySize = maxY - minY + 1, zSize = maxZ - minZ + 1;
        if (xSize < 3 || ySize < 3 || zSize < 3 || (long) xSize * ySize * zSize != parts.size()) return null;

        int hybrid = 0, craft = 0, pattern = 0, speed = 0;
        boolean upload = false;
        for (BlockPos pos : parts) {
            int surfaces = boundary(pos.getX(), minX, maxX) + boundary(pos.getY(), minY, maxY)
                    + boundary(pos.getZ(), minZ, maxZ);
            Part part = partAt(world, pos);
            if (surfaces >= 2) {
                if (part != Part.FRAME) return null;
            } else if (surfaces == 1) {
                if (part != Part.WALL && part != Part.GLASS) return null;
            } else {
                switch (part) {
                    case HYBRID -> hybrid++;
                    case CRAFTER -> craft++;
                    case PATTERN -> pattern++;
                    case SPEED -> speed++;
                    case UPLOAD -> upload = true;
                    default -> { return null; }
                }
            }
        }
        if (hybrid == 0) return null;
        return new MatrixStructure(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ),
                (hybrid + craft) * 512, (hybrid + pattern) * 72,
                CRAFT_TICKS[Math.min(hybrid + speed, CRAFT_TICKS.length - 1)], upload);
    }

    private static int boundary(int value, int min, int max) {
        return value == min || value == max ? 1 : 0;
    }

    static Part partAt(World world, BlockPos pos) {
        return world.isBlockLoaded(pos) ? Part.of(world.getBlockState(pos).getBlock().getRegistryName()) : null;
    }

    static boolean inside(BlockPos pos, BlockPos min, BlockPos max) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }
}
