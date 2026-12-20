package com.extendedae_plus.client;

import ae2.client.render.crafting.CraftingCubeModel;
import com.extendedae_plus.AcceleratorTier;
import com.extendedae_plus.ExtendedAEPlus;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ICustomModelLoader;
import net.minecraftforge.client.model.IModel;

import java.util.HashMap;
import java.util.Map;

// AE2S's built-in loader only accepts the ae2 namespace. Resolve our formed
// variants before texture stitching so Forge also sees their ring and light sprites.
final class AcceleratorModelLoader implements ICustomModelLoader {
    private final Map<String, IModel> models = new HashMap<>();

    AcceleratorModelLoader() {
        for (var tier : AcceleratorTier.values()) {
            var visual = tier.getVisualDefinition();
            var path = visual.formedModel().getPath();
            var model = new CraftingCubeModel(visual);
            models.put(path, model);
            models.put(path.substring("block/".length()), model);
        }
    }

    private static String path(ResourceLocation location) {
        String path = location.getPath();
        return path.startsWith("models/") ? path.substring("models/".length()) : path;
    }

    @Override
    public boolean accepts(ResourceLocation location) {
        return ExtendedAEPlus.ID.equals(location.getNamespace()) && models.containsKey(path(location));
    }

    @Override
    public IModel loadModel(ResourceLocation location) {
        return models.get(path(location));
    }

    @Override
    public void onResourceManagerReload(IResourceManager manager) {
        // CraftingCubeModel stores only resource IDs. Forge bakes fresh sprites on reload.
    }
}
