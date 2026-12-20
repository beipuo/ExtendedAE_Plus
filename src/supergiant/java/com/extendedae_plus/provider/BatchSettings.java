package com.extendedae_plus.provider;

import ae2.api.crafting.IPatternDetails;
import ae2.api.networking.IGrid;
import ae2.api.stacks.KeyCounter;
import ae2.helpers.patternprovider.PatternProviderLogic;
import ae2.helpers.patternprovider.PseudoPatternDetails;
import ae2.me.service.CraftingService;
import com.extendedae_plus.PlusConfig;
import net.minecraft.nbt.NBTTagCompound;

public record BatchSettings(boolean enabled, int inputLimit) {
    private static final String KEY = "extendedae_plus:batch";

    public interface View {
        BatchSettings eaep$settings();
        void eaep$toggle();
        void eaep$setLimit(int limit);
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

    // The per-provider cap is also checked at commit. Round-robin division
    // belongs to scheduling only: a probe can be followed by a smaller push.
    public int cap(IPatternDetails pattern, int requested) {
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
        } else {
            return scalingLimit(requested);
        }
        return max;
    }

    // 1.2.6 previews one copy but delivers totals. Size the selected keys,
    // not every unused alternative in the pattern. Always permit one recipe.
    public int selectedLimit(KeyCounter[] inputs, int copies, int requested) {
        if (requested <= 1) return requested;
        if (!enabled) return 1;
        if (inputLimit == 0) return scalingLimit(requested);
        int max = requested;
        for (var input : inputs) {
            for (var entry : input) {
                long total = entry.getLongValue();
                if (total <= 0) continue;
                long perCopy = 1 + (total - 1) / copies;
                long units = (long) inputLimit * Math.max(1, entry.getKey().getAmountPerUnit());
                max = (int) Math.min(max, Math.max(1, units / perCopy));
            }
        }
        return max;
    }

    private int scalingLimit(int requested) {
        return PlusConfig.smartScalingMaxMultiplier > 0
                ? Math.min(requested, PlusConfig.smartScalingMaxMultiplier) : requested;
    }

    public int limit(IGrid grid, IPatternDetails pattern, int requested, boolean selecting) {
        int max = selecting && inputLimit > 0 && enabled ? requested : cap(pattern, requested);
        if (max > 1 && PlusConfig.providerRoundRobinEnable && grid != null
                && grid.getCraftingService() instanceof CraftingService service) {
            int providers = 0;
            for (var provider : service.getProvidersSnapshot(PseudoPatternDetails.unwrap(pattern))) {
                if (provider instanceof PatternProviderLogic logic ? logic.canAccept(pattern) : !provider.isBusy()) {
                    providers++;
                }
            }
            if (providers > 1) max = Math.min(max, 1 + (requested - 1) / providers);
        }
        return max;
    }
}
