package com.extendedae_plus.provider;

import ae2.api.networking.GridFlags;
import ae2.helpers.patternprovider.PatternProviderLogic;
import ae2.helpers.patternprovider.PatternProviderLogicHost;
import ae2.tile.grid.AENetworkedTile;
import com.extendedae_plus.Content;
import net.minecraft.item.ItemStack;

import java.util.HashSet;
import java.util.Set;

public final class ControllerTile extends AENetworkedTile {
    public ControllerTile() {
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(1);
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.CONTROLLER);
    }

    Set<PatternProviderLogic> providers() {
        var grid = getMainNode().getGrid();
        if (grid == null || !getMainNode().isActive()) return Set.of();
        var result = new HashSet<PatternProviderLogic>();
        for (var node : grid.getNodes()) {
            if (node.getOwner() instanceof PatternProviderLogicHost host && !host.isReadOnly()) {
                result.add(host.getLogic());
            }
        }
        return result;
    }
}
