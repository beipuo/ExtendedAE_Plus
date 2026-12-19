package com.extendedae_plus.matrix;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UltimateBlueprint {
    private static final String RESOURCE = "/assets/extendedae_plus/structures/ultimate_super_assembler_matrix.json";
    public static final BlockPos SIZE = new BlockPos(14, 16, 14);
    private static final BlockPos LAST = SIZE.add(-1, -1, -1);
    private static final List<BlockPos> ANCHORS = List.of(
            new BlockPos(6, 4, 6), new BlockPos(7, 4, 6),
            new BlockPos(6, 4, 7), new BlockPos(7, 4, 7));
    private final Map<BlockPos, MatrixStructure.Part> parts;

    private static final class Resource {
        private static final UltimateBlueprint BLUEPRINT = read();

        private static UltimateBlueprint read() {
            try {
                return load();
            } catch (IOException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }

    public static UltimateBlueprint get() {
        return Resource.BLUEPRINT;
    }

    private UltimateBlueprint(Map<BlockPos, MatrixStructure.Part> parts) {
        this.parts = Map.copyOf(parts);
    }

    public static UltimateBlueprint load() throws IOException {
        var stream = UltimateBlueprint.class.getResourceAsStream(RESOURCE);
        if (stream == null) throw new IOException("Missing ultimate assembler matrix blueprint: " + RESOURCE);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
            var parts = new LinkedHashMap<BlockPos, MatrixStructure.Part>();
            for (var entry : root.getAsJsonArray("blocks")) {
                var block = entry.getAsJsonObject();
                String state = block.get("state").getAsString();
                int properties = state.indexOf('[');
                String name = properties < 0 ? state : state.substring(0, properties);
                if (name.equals("minecraft:air")) continue;
                MatrixStructure.Part part = name.equals("expatternprovider:assembler_matrix_glass")
                        ? MatrixStructure.Part.GLASS : MatrixStructure.Part.of(new ResourceLocation(name));
                var xyz = block.getAsJsonArray("pos");
                var pos = new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt());
                if (part == null || pos.getX() < 0 || pos.getY() < 0 || pos.getZ() < 0
                        || pos.getX() > LAST.getX() || pos.getY() > LAST.getY() || pos.getZ() > LAST.getZ()
                        || parts.putIfAbsent(pos, part) != null) {
                    throw new IOException("Invalid ultimate matrix blueprint entry at " + pos + ": " + name);
                }
            }
            if (parts.size() != 1280 || ANCHORS.stream().anyMatch(p -> parts.get(p) != MatrixStructure.Part.UPLOAD)) {
                throw new IOException("Invalid ultimate matrix blueprint parts or anchors");
            }
            return new UltimateBlueprint(parts);
        } catch (RuntimeException ex) {
            throw new IOException("Unable to read ultimate matrix blueprint", ex);
        }
    }

    public Map<BlockPos, MatrixStructure.Part> parts() {
        return parts;
    }

    public MatrixStructure findAtUploadCore(World world, BlockPos uploadCore) {
        if (MatrixStructure.partAt(world, uploadCore) != MatrixStructure.Part.UPLOAD) return null;
        for (BlockPos anchor : ANCHORS) {
            BlockPos origin = uploadCore.subtract(anchor);
            MatrixStructure match = matchAt(world, origin);
            if (match != null) return match;
        }
        return null;
    }

    MatrixStructure findFromMember(World world, BlockPos member) {
        var type = MatrixStructure.partAt(world, member);
        if (type == MatrixStructure.Part.UPLOAD) return findAtUploadCore(world, member);
        if (type == null) return null;
        for (var entry : parts.entrySet()) {
            if (entry.getValue() != type) continue;
            BlockPos origin = member.subtract(entry.getKey());
            if (ANCHORS.stream().anyMatch(anchor ->
                    MatrixStructure.partAt(world, origin.add(anchor)) != MatrixStructure.Part.UPLOAD)) continue;
            MatrixStructure match = matchAt(world, origin);
            if (match != null) return match;
        }
        return null;
    }

    MatrixStructure matchAt(World world, BlockPos origin) {
        for (var entry : parts.entrySet()) {
            if (MatrixStructure.partAt(world, origin.add(entry.getKey())) != entry.getValue()) return null;
        }
        return new MatrixStructure(origin, origin.add(LAST), Integer.MAX_VALUE, 22_464, 1, true);
    }
}
