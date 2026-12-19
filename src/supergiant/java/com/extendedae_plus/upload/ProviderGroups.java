package com.extendedae_plus.upload;

import ae2.api.stacks.AEItemKey;
import ae2.container.me.patternencode.ProviderSelectionSession.Host;
import ae2.core.worlddata.PatternProviderMappingData;
import ae2.me.service.ActivePatternProviderDirectory;
import ae2.me.service.ActivePatternProviderDirectory.ProviderDescriptor;
import ae2.me.service.ActivePatternProviderDirectory.ProviderKey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ProviderGroups {
    private final Map<ProviderKey, List<ProviderDescriptor>> members = new IdentityHashMap<>();
    private final Map<Long, String> names = new HashMap<>();

    public List<ProviderDescriptor> collect(Host host, ActivePatternProviderDirectory directory,
                                            boolean assemblers, UploadPreferences settings) {
        var descriptors = host.selectableProviders(directory, assemblers);
        members.clear();
        var result = new ArrayList<ProviderDescriptor>();
        if (settings.grouped()) {
            Map<String, List<ProviderDescriptor>> groups = new LinkedHashMap<>();
            for (var descriptor : descriptors) {
                groups.computeIfAbsent(descriptor.providerName(), key -> new ArrayList<>()).add(descriptor);
            }
            AEItemKey encoded = null;
            if (groups.size() < descriptors.size()) encoded = AEItemKey.of(host.getEncodedPattern());
            for (var group : groups.values()) {
                var target = group.getFirst();
                int free = 0;
                int bestFree = 0;
                for (var machine : group) {
                    var container = host.resolveProvider(directory, machine.providerKey(), assemblers);
                    if (container == null || container.isReadOnly()) continue;
                    free = (int) Math.min(Integer.MAX_VALUE, (long) free + machine.emptySlots());
                    if (machine.emptySlots() > bestFree && (encoded == null || !container.containsPattern(encoded))) {
                        target = machine;
                        bestFree = machine.emptySlots();
                    }
                }
                members.put(target.providerKey(), group);
                result.add(row(target, free, group.size(), settings));
            }
        } else {
            for (var machine : descriptors) {
                members.put(machine.providerKey(), List.of(machine));
                result.add(row(machine, machine.emptySlots(), 1, settings));
            }
        }
        result.sort(Comparator.comparing((ProviderDescriptor row) -> !settings.pinned(name(row)))
                .thenComparing(this::name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private static ProviderDescriptor row(ProviderDescriptor machine, int free, int count, UploadPreferences settings) {
        String display = (settings.pinned(machine.providerName()) ? "★ " : "") + machine.providerName();
        if (count > 1) display += " ×" + count;
        return new ProviderDescriptor(machine.providerKey(), machine.sortBy(), machine.group(), free,
                machine.acceptsProcessingPatterns(), machine.reference(), machine.hasLocation(), machine.locationDimension(),
                machine.locationPos(), machine.locationSide(), display, machine.providerClassName());
    }

    private String name(ProviderDescriptor row) {
        var group = members.get(row.providerKey());
        return group == null ? row.providerName() : group.getFirst().providerName();
    }

    public boolean matches(ProviderDescriptor row, PatternProviderMappingData mappings, String query) {
        String alias = RecipeAliases.alias(query);
        if (RecipeAliases.matches(name(row), alias)) return true;
        var group = members.get(row.providerKey());
        if (group == null) return ActivePatternProviderDirectory.matchesDirectoryQuery(row, mappings, query);
        for (var member : group) {
            if (ActivePatternProviderDirectory.matchesDirectoryQuery(member, mappings, query)) return true;
        }
        return false;
    }

    public void remember(long id, ProviderDescriptor row) {
        names.put(id, name(row));
    }

    public String nameOf(long id) { return names.get(id); }
    public void clearPageIds() { names.clear(); }
}
