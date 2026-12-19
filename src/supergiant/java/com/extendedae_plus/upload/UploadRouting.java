package com.extendedae_plus.upload;

import ae2.api.networking.IGrid;
import ae2.container.me.patternencode.PatternProviderUploadService;
import ae2.core.worlddata.PatternProviderMappingData;
import ae2.crafting.pattern.AEProcessingPattern;
import ae2.helpers.patternprovider.PatternContainer;
import ae2.helpers.patternprovider.PatternInventory.Transfer;
import ae2.me.service.ActivePatternProviderDirectory;
import com.extendedae_plus.mixin.UploadSlotAccess;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

public final class UploadRouting {
    public interface Matrix {
        boolean hasUploadCore();
    }

    private UploadRouting() {}

    // Native location bindings take priority over a name alias, which in turn outranks unmapped machines.
    public static void preferAlias(List<PatternContainer> targets, IGrid grid, World world, String category) {
        String alias = RecipeAliases.alias(category);
        if (alias.isEmpty() || targets.size() < 2) return;
        var mapped = new HashSet<>(PatternProviderUploadService.findProcessingPatternUploadTargets(
                PatternProviderMappingData.get(world), grid, category));
        targets.sort(Comparator.comparingInt(target -> {
            if (mapped.contains(target)) return 0;
            return RecipeAliases.matches(target.getTerminalGroup().name().getUnformattedText(), alias) ? 1 : 2;
        }));
    }

    public static PatternContainer uniqueTarget(IGrid grid, World world, Transfer transfer, boolean automatic) {
        var directory = grid.getService(ActivePatternProviderDirectory.class);
        boolean assembler = transfer.isAssembler();
        String uid = transfer.details() instanceof AEProcessingPattern processing ? processing.getRecipeTypeUid() : "crafting";
        String alias = RecipeAliases.alias(uid);
        String search = alias;
        if (search.isEmpty() && uid != null && uid.indexOf(':') < 0 && uid.indexOf('.') < 0) {
            search = uid.substring(Math.max(uid.lastIndexOf(':'), uid.lastIndexOf('.')) + 1).replace('_', ' ');
        }
        var mapped = !assembler && uid != null && !uid.isBlank() && PatternProviderMappingData.isMappingEnabled()
                ? new HashSet<>(PatternProviderMappingData.get(world).getReferences(uid)) : java.util.Set.of();
        if (!assembler && (!automatic || mapped.isEmpty() && search.isBlank())) return null;
        var matches = new ArrayList<PatternContainer>();
        var matrices = new ArrayList<PatternContainer>();
        String name = null;
        boolean ambiguous = false;
        for (var descriptor : directory.getSelectableProviderDescriptors(assembler)) {
            if (descriptor.emptySlots() <= 0) continue;
            var target = directory.resolveSelectableProvider(descriptor.providerKey(), assembler);
            if (target == null || target.isReadOnly() || target.containsPattern(transfer.key())) continue;
            if (assembler && target instanceof Matrix matrix && matrix.hasUploadCore()) matrices.add(target);
            if (!automatic || ambiguous) continue;
            boolean hit = mapped.isEmpty() ? RecipeAliases.matches(descriptor.providerName(), search)
                    : descriptor.reference() != null && mapped.contains(descriptor.reference());
            if (!hit) continue;
            if (name != null && !name.equals(descriptor.providerName())) {
                ambiguous = true;
                continue;
            }
            name = descriptor.providerName();
            matches.add(target);
        }
        var eligible = !ambiguous && !matches.isEmpty() ? matches : matrices;
        eligible.sort(Comparator.comparingInt(directory::getEmptySlots).reversed());
        for (var candidate : eligible) {
            if (UploadSlotAccess.eaep$findSlot(candidate, transfer) != null) return candidate;
        }
        return null;
    }
}
