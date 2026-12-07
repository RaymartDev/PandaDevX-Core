package dev.pandadevx.core.runtime.asset;

import com.google.gson.JsonObject;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import java.util.Collection;
import java.util.Map;

/**
 * Version-specific resource pack schema adapter for a pinned Minecraft client version.
 * Implementations live under {@code dev.pandadevx.core.runtime.minecraft.v<version>} and own
 * version-dependent pack metadata and item model definition formats.
 */
public interface ResourcePackLayout {
    String minecraftVersion();

    /** Primary integer {@code pack_format} reported in the compiled manifest. */
    int packFormat();

    /** Builds the version-specific {@code pack.mcmeta} JSON object. */
    JsonObject packMetadata(String description);

    /**
     * Emits version-specific item model definition entries keyed by archive path
     * (for example, {@code assets/<ns>/items/<path>.json} on Minecraft 1.21.4+).
     */
    Map<String, JsonObject> itemDefinitions(Collection<ModelAsset> models);
}
