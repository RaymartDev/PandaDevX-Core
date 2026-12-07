package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.runtime.asset.ResourcePackLayout;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.bukkit.NamespacedKey;

/**
 * Resource pack format 75.0 and {@code items/} model definitions used by Minecraft Java Edition 1.21.11.
 */
public final class ResourcePackFormat implements ResourcePackLayout {
    private static final int FORMAT_MAJOR = 75;
    private static final int FORMAT_MINOR = 0;

    @Override
    public String minecraftVersion() {
        return "1.21.11";
    }

    @Override
    public int packFormat() {
        return FORMAT_MAJOR;
    }

    @Override
    public JsonObject packMetadata(String description) {
        Objects.requireNonNull(description, "description");
        JsonObject pack = new JsonObject();
        pack.addProperty("description", description);
        pack.addProperty("pack_format", FORMAT_MAJOR);
        pack.add("min_format", formatRange());
        pack.add("max_format", formatRange());
        JsonObject root = new JsonObject();
        root.add("pack", pack);
        return root;
    }

    @Override
    public Map<String, JsonObject> itemDefinitions(Collection<ModelAsset> models) {
        Objects.requireNonNull(models, "models");
        TreeMap<String, JsonObject> entries = new TreeMap<>();
        for (ModelAsset model : models) {
            NamespacedKey id = model.id();
            String path = "assets/" + id.getNamespace() + "/items/" + id.getKey() + ".json";
            JsonObject definition = new JsonObject();
            definition.addProperty("type", "minecraft:model");
            definition.addProperty("model", id.toString());
            JsonObject root = new JsonObject();
            root.add("model", definition);
            entries.put(path, root);
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    private static JsonArray formatRange() {
        JsonArray array = new JsonArray();
        array.add(FORMAT_MAJOR);
        array.add(FORMAT_MINOR);
        return array;
    }
}
