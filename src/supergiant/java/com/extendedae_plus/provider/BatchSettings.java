package com.extendedae_plus.provider;

import ae2.api.crafting.IPatternDetails;
import ae2.api.networking.IGrid;
import ae2.helpers.patternprovider.PatternProviderLogic;
import ae2.me.service.CraftingService;
import com.extendedae_plus.PlusConfig;
import net.minecraft.nbt.NBTTagCompound;

public record BatchSettings(boolean enabled, int inputLimit) {
    private static final String KEY = "extendedae_plus:batch";

    public interface View {
        BatchSettings eaep$settings();
    }

    public interface Host {
        BatchSettings eaep$getBatch();
        void eaep$setBatch(BatchSettings settings);
    }

    public BatchSettings {
        inputLimit = Math.max(0, inputLimit);
    }

    public static BatchSettings defaults() {
        return new BatchSettings(PlusConfig.smartDoublingEnabled, 0);
    }

    public static BatchSettings get(PatternProviderLogic logic) {
        return ((Host) logic).eaep$getBatch();
    }

    public void apply(PatternProviderLogic logic) {
        Host host = (Host) logic;
        if (!equals(host.eaep$getBatch())) {
            host.eaep$setBatch(this);
            logic.saveChanges();
        }
    }

    public void write(NBTTagCompound tag) {
        var settings = new NBTTagCompound();
        settings.setBoolean("enabled", enabled);
        settings.setInteger("inputLimit", inputLimit);
        tag.setTag(KEY, settings);
    }

    public static BatchSettings read(NBTTagCompound tag, BatchSettings fallback) {
        if (!tag.hasKey(KEY, 10)) return fallback;
        var settings = tag.getCompoundTag(KEY);
        return new BatchSettings(settings.getBoolean("enabled"), settings.getInteger("inputLimit"));
    }

    public int limit(IGrid grid, IPatternDetails pattern, int requested) {
        if (requested <= 1) return requested;
        if (!enabled) return 1;
        int max = requested;
        if (inputLimit > 0) {
            for (var input : pattern.getInputs()) {
                for (var stack : input.possibleInputs()) {
                    if (stack.amount() <= 0 || input.getMultiplier() <= 0) continue;
                    long units = (long) inputLimit * Math.max(1, stack.what().getAmountPerUnit());
                    long operations = units / stack.amount() / input.getMultiplier();
                    max = (int) Math.min(max, Math.max(1, operations));
                }
            }
        } else if (PlusConfig.smartScalingMaxMultiplier > 0) {
            max = Math.min(max, PlusConfig.smartScalingMaxMultiplier);
        }
        if (max > 1 && PlusConfig.providerRoundRobinEnable && grid != null
                && grid.getCraftingService() instanceof CraftingService service) {
            int providers = service.getProvidersSnapshot(pattern).size();
            if (providers > 1) max = Math.min(max, 1 + (requested - 1) / providers);
        }
        return max;
    }
}
