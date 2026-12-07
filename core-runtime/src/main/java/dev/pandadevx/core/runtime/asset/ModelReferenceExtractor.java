package dev.pandadevx.core.runtime.asset;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.pandadevx.core.api.AssetKeys;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.api.AssetValidationException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.bukkit.NamespacedKey;

/** Parses Minecraft model JSON and validates its parent and texture references. */
final class ModelReferenceExtractor {
    private ModelReferenceExtractor() {}

    record ModelReferences(Optional<NamespacedKey> parent, Set<NamespacedKey> textures) {}

    static ModelReferences extract(ModelAsset model) {
        NamespacedKey modelId = model.id();
        JsonObject root = parseRoot(modelId, model.modelJson());
        Optional<NamespacedKey> parent = extractParent(modelId, root);
        Set<NamespacedKey> textures = extractTextures(modelId, root);
        return new ModelReferences(parent, Collections.unmodifiableSet(textures));
    }

    private static JsonObject parseRoot(NamespacedKey modelId, String json) {
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
                throw new AssetValidationException(
                        "Model '" + modelId + "' JSON root must be an object", modelId.toString());
            }
            return parsed.getAsJsonObject();
        } catch (JsonParseException failure) {
            throw new AssetValidationException(
                    "Model '" + modelId + "' contains malformed JSON: " + failure.getMessage(),
                    modelId.toString());
        }
    }

    private static Optional<NamespacedKey> extractParent(NamespacedKey modelId, JsonObject root) {
        if (!root.has("parent") || root.get("parent").isJsonNull()) {
            return Optional.empty();
        }
        JsonElement parentElement = root.get("parent");
        if (!parentElement.isJsonPrimitive() || !parentElement.getAsJsonPrimitive().isString()) {
            throw new AssetValidationException(
                    "Model '" + modelId + "' field 'parent' must be a string", modelId.toString());
        }
        String rawParent = parentElement.getAsString();
        try {
            return Optional.of(AssetKeys.parseResourceLocation(rawParent, "model '" + modelId + "' parent"));
        } catch (AssetValidationException failure) {
            throw new AssetValidationException(failure.getMessage(), List.of(modelId.toString(), rawParent));
        }
    }

    private static Set<NamespacedKey> extractTextures(NamespacedKey modelId, JsonObject root) {
        if (!root.has("textures") || root.get("textures").isJsonNull()) {
            return Set.of();
        }
        JsonElement texturesElement = root.get("textures");
        if (!texturesElement.isJsonObject()) {
            throw new AssetValidationException(
                    "Model '" + modelId + "' field 'textures' must be an object", modelId.toString());
        }
        Set<NamespacedKey> refs = new LinkedHashSet<>();
        for (Map.Entry<String, JsonElement> entry : texturesElement.getAsJsonObject().entrySet()) {
            String slot = entry.getKey();
            JsonElement value = entry.getValue();
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
                throw new AssetValidationException(
                        "Model '" + modelId + "' texture '" + slot + "' must be a string",
                        List.of(modelId.toString(), slot));
            }
            String rawRef = value.getAsString();
            if (rawRef.isBlank()) {
                throw new AssetValidationException(
                        "Model '" + modelId + "' texture '" + slot + "' must not be blank",
                        List.of(modelId.toString(), slot));
            }
            if (rawRef.startsWith("#")) {
                if (rawRef.length() == 1) {
                    throw new AssetValidationException(
                            "Model '" + modelId + "' texture '" + slot + "' has empty variable reference '#'",
                            List.of(modelId.toString(), rawRef));
                }
                continue;
            }
            try {
                refs.add(AssetKeys.parseResourceLocation(rawRef, "model '" + modelId + "' texture '" + slot + "'"));
            } catch (AssetValidationException failure) {
                throw new AssetValidationException(failure.getMessage(), List.of(modelId.toString(), rawRef));
            }
        }
        return refs;
    }
}
