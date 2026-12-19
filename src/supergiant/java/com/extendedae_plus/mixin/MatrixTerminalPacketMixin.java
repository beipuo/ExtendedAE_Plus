package com.extendedae_plus.mixin;

import ae2.api.implementations.blockentities.PatternContainerGroup;
import ae2.core.network.ClientboundPacket;
import ae2.core.network.clientbound.PatternAccessTerminalPacket;
import com.extendedae_plus.matrix.MatrixStructure;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = PatternAccessTerminalPacket.class, remap = false)
public abstract class MatrixTerminalPacketMixin {
    private static final int EAEP_BATCH = 256;
    @Shadow private boolean fullUpdate;
    @Shadow private long inventoryId;
    @Shadow private int inventorySize;
    @Shadow private long sortBy;
    @Shadow private boolean canEditTerminalName;
    @Shadow private boolean canModifyTerminalVisibility;
    @Shadow private boolean readOnly;
    @Shadow private PatternContainerGroup group;
    @Shadow private Int2ObjectMap<ItemStack> slots;

    // The other 4096 comparison bounds actual stack payload entries and remains in force.
    @ModifyConstant(method = "writeRaw", constant = @Constant(intValue = 4096, ordinal = 1))
    private int eaep$writeInventorySize(int original) {
        return MatrixStructure.MAX_PATTERN_SLOTS;
    }

    @ModifyConstant(method = "readRaw", constant = @Constant(intValue = 4096, ordinal = 0))
    private int eaep$readInventorySize(int original) {
        return MatrixStructure.MAX_PATTERN_SLOTS;
    }

    @Inject(method = "createPackets", at = @At("HEAD"), cancellable = true)
    private static void eaep$splitMatrixUpdate(PatternAccessTerminalPacket packet, int windowId,
                                               CallbackInfoReturnable<List<ClientboundPacket>> result) {
        var update = (MatrixTerminalPacketMixin) (Object) packet;
        if (update.slots.size() <= EAEP_BATCH) return;
        if (update.fullUpdate && update.inventorySize <= 4096) return;
        if (!update.fullUpdate && update.slots.size() <= 4096
                && update.slots.keySet().intStream().noneMatch(slot -> slot >= 4096)) return;

        var packets = new ArrayList<ClientboundPacket>();
        if (update.fullUpdate) {
            var empty = PatternAccessTerminalPacket.fullUpdate(update.inventoryId, update.inventorySize, update.sortBy,
                    update.canEditTerminalName, update.canModifyTerminalVisibility, update.readOnly, update.group,
                    Int2ObjectMaps.emptyMap());
            var wire = PatternAccessTerminalPacket.createPackets(empty, windowId);
            if (wire == null) {
                result.setReturnValue(null);
                return;
            }
            packets.addAll(wire);
        }

        var entries = Int2ObjectMaps.fastIterator(update.slots);
        while (entries.hasNext()) {
            var batch = new Int2ObjectOpenHashMap<ItemStack>(EAEP_BATCH);
            while (entries.hasNext() && batch.size() < EAEP_BATCH) {
                var entry = entries.next();
                batch.put(entry.getIntKey(), entry.getValue());
            }
            var wire = PatternAccessTerminalPacket.createPackets(
                    PatternAccessTerminalPacket.incrementalUpdate(update.inventoryId, batch), windowId);
            if (wire == null) {
                result.setReturnValue(null);
                return;
            }
            packets.addAll(wire);
        }
        result.setReturnValue(List.copyOf(packets));
    }
}
