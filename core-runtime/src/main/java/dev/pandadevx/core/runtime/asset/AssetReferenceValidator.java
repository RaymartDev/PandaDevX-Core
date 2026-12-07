package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetService.GlyphAsset;
import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.runtime.asset.ModelReferenceExtractor.ModelReferences;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.NamespacedKey;

/**
 * Checks model parents, model textures and glyph textures against the registered set.
 * References in the {@code minecraft} namespace resolve to vanilla assets.
 * Shared by registry sealing and pack compilation.
 */
final class AssetReferenceValidator {
    private AssetReferenceValidator() {}

    static void validate(Map<NamespacedKey, ModelReferences> models, Set<NamespacedKey> textures,
                         Collection<GlyphAsset> glyphs) {
        List<String> errors = new ArrayList<>();
        Set<String> offendingKeys = new LinkedHashSet<>();

        for (Map.Entry<NamespacedKey, ModelReferences> entry : models.entrySet()) {
            NamespacedKey modelId = entry.getKey();
            ModelReferences refs = entry.getValue();
            if (refs.parent().isPresent()) {
                NamespacedKey parentId = refs.parent().get();
                if (!isVanilla(parentId) && !models.containsKey(parentId)) {
                    errors.add("Model '" + modelId + "' references missing parent model '" + parentId + "'");
                    offendingKeys.add(modelId.toString());
                    offendingKeys.add(parentId.toString());
                } else if (!isVanilla(parentId)) {
                    detectParentCycle(modelId, models, errors, offendingKeys);
                }
            }
            for (NamespacedKey textureId : refs.textures()) {
                if (!isVanilla(textureId) && !textures.contains(textureId)) {
                    errors.add("Model '" + modelId + "' references missing texture '" + textureId + "'");
                    offendingKeys.add(modelId.toString());
                    offendingKeys.add(textureId.toString());
                }
            }
        }

        for (GlyphAsset glyph : glyphs) {
            NamespacedKey textureId = glyph.textureId();
            if (!isVanilla(textureId) && !textures.contains(textureId)) {
                errors.add("Glyph '" + glyph.id() + "' references missing texture '" + textureId + "'");
                offendingKeys.add(glyph.id().toString());
                offendingKeys.add(textureId.toString());
            }
        }

        if (!errors.isEmpty()) {
            throw new AssetValidationException("Asset validation failed: " + String.join("; ", errors),
                    List.copyOf(offendingKeys));
        }
    }

    static boolean isVanilla(NamespacedKey key) {
        return NamespacedKey.MINECRAFT.equals(key.getNamespace());
    }

    private static void detectParentCycle(NamespacedKey startModelId, Map<NamespacedKey, ModelReferences> models,
                                          List<String> errors, Set<String> offendingKeys) {
        Set<NamespacedKey> visited = new HashSet<>();
        visited.add(startModelId);
        NamespacedKey current = startModelId;
        while (true) {
            ModelReferences refs = models.get(current);
            if (refs == null || refs.parent().isEmpty()) {
                return;
            }
            NamespacedKey next = refs.parent().get();
            if (isVanilla(next) || !models.containsKey(next)) {
                return;
            }
            if (!visited.add(next)) {
                errors.add("Model '" + startModelId + "' has a circular parent chain involving '" + next + "'");
                offendingKeys.add(startModelId.toString());
                offendingKeys.add(next.toString());
                return;
            }
            current = next;
        }
    }
}
