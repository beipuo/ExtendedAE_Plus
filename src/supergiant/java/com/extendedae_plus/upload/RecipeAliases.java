package com.extendedae_plus.upload;

import ae2.core.AELog;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.common.Loader;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class RecipeAliases {
    private static final Map<String, String> aliases = new HashMap<>();

    private RecipeAliases() {}

    public static void load() {
        aliases.clear();
        var path = Loader.instance().getConfigDir().toPath().resolve("extendedae_plus/recipe_type_names.json");
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, "{}\n");
            }
            var json = new JsonParser().parse(Files.readString(path)).getAsJsonObject();
            for (var entry : json.entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) continue;
                String value = entry.getValue().getAsString().trim();
                if (!value.isEmpty() && value.length() <= 256) {
                    aliases.put(entry.getKey().trim().toLowerCase(Locale.ROOT), value);
                }
            }
        } catch (IOException | RuntimeException error) {
            AELog.warn(error, "Unable to read ExtendedAE Plus recipe aliases from %s", path);
        }
    }

    public static String alias(String uid) {
        if (uid == null || uid.isBlank()) return "";
        String key = uid.trim().toLowerCase(Locale.ROOT);
        String value = aliases.get(key);
        if (value != null) return value;
        if (key.indexOf(':') >= 0 || key.indexOf('.') >= 0) return "";
        String path = key.substring(key.lastIndexOf(':') + 1);
        return aliases.getOrDefault(path, aliases.getOrDefault(path.substring(path.lastIndexOf('.') + 1), ""));
    }

    public static boolean matches(String name, String query) {
        return !query.isEmpty() && name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
    }
}
