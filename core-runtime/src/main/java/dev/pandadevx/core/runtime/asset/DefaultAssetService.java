package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.runtime.asset.ModelReferenceExtractor.ModelReferences;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;

/**
 * Startup-scoped asset registry and deterministic glyph allocator.
 * All mutations run on the configured server thread guard; sealing validates cross-references
 * atomically and persists stable PUA glyph allocations.
 */
public final class DefaultAssetService implements AssetService, Listener, AutoCloseable {
    private static final Comparator<NamespacedKey> KEY_ORDER = Comparator.comparing(NamespacedKey::toString);

    private final GlyphAllocationStore allocationStore;
    private final DeterministicGlyphAllocator glyphAllocator;
    private final Runnable threadGuard;

    private final Map<Plugin, Set<OwnedScope>> owners = new HashMap<>();
    private final Map<NamespacedKey, OwnedEntry<TextureAsset>> textures = new TreeMap<>(KEY_ORDER);
    private final Map<NamespacedKey, OwnedEntry<ModelAsset>> models = new TreeMap<>(KEY_ORDER);
    private final Map<NamespacedKey, ModelReferences> modelReferences = new TreeMap<>(KEY_ORDER);
    private final Map<NamespacedKey, OwnedEntry<GlyphAsset>> glyphs = new TreeMap<>(KEY_ORDER);

    private Plugin hostPlugin;
    private RegistrationState state = RegistrationState.OPEN;
    private AssetSnapshot sealedSnapshot;

    public DefaultAssetService(GlyphAllocationStore allocationStore) {
        this(allocationStore, new DeterministicGlyphAllocator(), DefaultAssetService::requirePrimaryThread);
    }

    public DefaultAssetService(GlyphAllocationStore allocationStore,
                               DeterministicGlyphAllocator glyphAllocator,
                               Runnable threadGuard) {
        this.allocationStore = Objects.requireNonNull(allocationStore, "allocationStore");
        this.glyphAllocator = Objects.requireNonNull(glyphAllocator, "glyphAllocator");
        this.threadGuard = Objects.requireNonNull(threadGuard, "threadGuard");
    }

    public void start(Plugin plugin, Consumer<Runnable> onClose) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(onClose, "onClose");
        threadGuard.run();
        this.hostPlugin = plugin;
        onClose.accept(this::close);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public RegistrationState registrationState() {
        threadGuard.run();
        return state;
    }

    @Override
    public Scope openScope(Plugin owner) {
        threadGuard.run();
        Objects.requireNonNull(owner, "owner");
        requireOpen();
        if (!owner.isEnabled()) {
            throw new IllegalStateException("Asset registration requires an enabled owner plugin: " + owner.getName());
        }
        OwnedScope scope = new OwnedScope(owner);
        owners.computeIfAbsent(owner, ignored -> new HashSet<>()).add(scope);
        return scope;
    }

    @Override
    public AssetSnapshot seal() {
        threadGuard.run();
        requireOpen();
        validateCrossReferences();

        Map<NamespacedKey, Integer> existing = allocationStore.load();
        Map<NamespacedKey, Integer> merged = glyphAllocator.allocate(glyphs.keySet(), existing);
        if (!merged.equals(existing)) {
            allocationStore.save(merged);
        }

        Map<NamespacedKey, TextureAsset> textureMap = new LinkedHashMap<>();
        for (Map.Entry<NamespacedKey, OwnedEntry<TextureAsset>> entry : textures.entrySet()) {
            textureMap.put(entry.getKey(), entry.getValue().asset());
        }
        Map<NamespacedKey, ModelAsset> modelMap = new LinkedHashMap<>();
        for (Map.Entry<NamespacedKey, OwnedEntry<ModelAsset>> entry : models.entrySet()) {
            modelMap.put(entry.getKey(), entry.getValue().asset());
        }
        Map<NamespacedKey, AllocatedGlyph> glyphMap = new LinkedHashMap<>();
        for (Map.Entry<NamespacedKey, OwnedEntry<GlyphAsset>> entry : glyphs.entrySet()) {
            NamespacedKey glyphId = entry.getKey();
            int codepoint = merged.get(glyphId);
            glyphMap.put(glyphId, new AllocatedGlyph(entry.getValue().asset(), codepoint));
        }

        sealedSnapshot = new AssetSnapshot(textureMap, modelMap, glyphMap);
        state = RegistrationState.SEALED;
        return sealedSnapshot;
    }

    @Override
    public Optional<AssetSnapshot> snapshot() {
        threadGuard.run();
        return Optional.ofNullable(sealedSnapshot);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOwnerDisable(PluginDisableEvent event) {
        closeOwnerScopes(event.getPlugin());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(ServerLoadEvent event) {
        if (state == RegistrationState.OPEN) {
            try {
                seal();
            } catch (RuntimeException failure) {
                if (hostPlugin != null) {
                    hostPlugin.getLogger().log(Level.SEVERE,
                            "Failed to seal asset registry on server load: " + failure.getMessage(), failure);
                }
            }
        }
    }

    @Override
    public void close() {
        threadGuard.run();
        if (hostPlugin != null) {
            HandlerList.unregisterAll(this);
            hostPlugin = null;
        }
        state = RegistrationState.CLOSED;
        for (Set<OwnedScope> scopes : new ArrayList<>(owners.values())) {
            for (OwnedScope scope : new ArrayList<>(scopes)) {
                scope.markClosed();
            }
        }
        owners.clear();
        textures.clear();
        models.clear();
        modelReferences.clear();
        glyphs.clear();
        sealedSnapshot = null;
    }

    private void closeOwnerScopes(Plugin owner) {
        Set<OwnedScope> scopes = owners.remove(owner);
        if (scopes == null) {
            return;
        }
        for (OwnedScope scope : new ArrayList<>(scopes)) {
            scope.closeInternal(false);
        }
    }

    private void requireOpen() {
        if (state == RegistrationState.SEALED) {
            throw new IllegalStateException("Asset registration window is already sealed");
        }
        if (state == RegistrationState.CLOSED) {
            throw new IllegalStateException("Asset service is closed");
        }
    }

    private void validateCrossReferences() {
        List<String> errors = new ArrayList<>();
        Set<String> offendingKeys = new LinkedHashSet<>();

        for (Map.Entry<NamespacedKey, ModelReferences> entry : modelReferences.entrySet()) {
            NamespacedKey modelId = entry.getKey();
            ModelReferences refs = entry.getValue();

            if (refs.parent().isPresent()) {
                NamespacedKey parentId = refs.parent().get();
                if (!isMinecraftNamespace(parentId) && !models.containsKey(parentId)) {
                    errors.add("Model '" + modelId + "' references missing parent model '" + parentId + "'");
                    offendingKeys.add(modelId.toString());
                    offendingKeys.add(parentId.toString());
                } else if (!isMinecraftNamespace(parentId)) {
                    detectParentCycle(modelId, errors, offendingKeys);
                }
            }

            for (NamespacedKey textureId : refs.textures()) {
                if (!isMinecraftNamespace(textureId) && !textures.containsKey(textureId)) {
                    errors.add("Model '" + modelId + "' references missing texture '" + textureId + "'");
                    offendingKeys.add(modelId.toString());
                    offendingKeys.add(textureId.toString());
                }
            }
        }

        for (Map.Entry<NamespacedKey, OwnedEntry<GlyphAsset>> entry : glyphs.entrySet()) {
            GlyphAsset glyph = entry.getValue().asset();
            NamespacedKey textureId = glyph.textureId();
            if (!isMinecraftNamespace(textureId) && !textures.containsKey(textureId)) {
                errors.add("Glyph '" + glyph.id() + "' references missing texture '" + textureId + "'");
                offendingKeys.add(glyph.id().toString());
                offendingKeys.add(textureId.toString());
            }
        }

        if (!errors.isEmpty()) {
            throw new AssetValidationException(
                    "Asset validation failed: " + String.join("; ", errors),
                    List.copyOf(offendingKeys));
        }
    }

    private void detectParentCycle(NamespacedKey startModelId, List<String> errors, Set<String> offendingKeys) {
        Set<NamespacedKey> visited = new HashSet<>();
        visited.add(startModelId);
        NamespacedKey current = startModelId;
        while (true) {
            ModelReferences refs = modelReferences.get(current);
            if (refs == null || refs.parent().isEmpty()) {
                return;
            }
            NamespacedKey next = refs.parent().get();
            if (isMinecraftNamespace(next) || !models.containsKey(next)) {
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

    private static boolean isMinecraftNamespace(NamespacedKey key) {
        return NamespacedKey.MINECRAFT.equals(key.getNamespace());
    }

    private static void requirePrimaryThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("AssetService operations must run on the Bukkit server thread");
        }
    }

    private record OwnedEntry<T>(Plugin owner, T asset) {}

    private final class OwnedScope implements Scope {
        private final Plugin owner;
        private final Set<NamespacedKey> ownedTextures = new HashSet<>();
        private final Set<NamespacedKey> ownedModels = new HashSet<>();
        private final Set<NamespacedKey> ownedGlyphs = new HashSet<>();
        private boolean closed;

        private OwnedScope(Plugin owner) {
            this.owner = owner;
        }

        @Override
        public void registerTexture(TextureAsset texture) {
            threadGuard.run();
            requireActiveScope();
            Objects.requireNonNull(texture, "texture");
            OwnedEntry<TextureAsset> existing = textures.get(texture.id());
            if (existing != null) {
                throw new AssetValidationException(
                        "Texture '" + texture.id() + "' is already registered by plugin '"
                                + existing.owner().getName() + "'",
                        texture.id().toString());
            }
            textures.put(texture.id(), new OwnedEntry<>(owner, texture));
            ownedTextures.add(texture.id());
        }

        @Override
        public void registerModel(ModelAsset model) {
            threadGuard.run();
            requireActiveScope();
            Objects.requireNonNull(model, "model");
            ModelReferences refs = ModelReferenceExtractor.extract(model);
            OwnedEntry<ModelAsset> existing = models.get(model.id());
            if (existing != null) {
                throw new AssetValidationException(
                        "Model '" + model.id() + "' is already registered by plugin '"
                                + existing.owner().getName() + "'",
                        model.id().toString());
            }
            models.put(model.id(), new OwnedEntry<>(owner, model));
            modelReferences.put(model.id(), refs);
            ownedModels.add(model.id());
        }

        @Override
        public void registerGlyph(GlyphAsset glyph) {
            threadGuard.run();
            requireActiveScope();
            Objects.requireNonNull(glyph, "glyph");
            OwnedEntry<GlyphAsset> existing = glyphs.get(glyph.id());
            if (existing != null) {
                throw new AssetValidationException(
                        "Glyph '" + glyph.id() + "' is already registered by plugin '"
                                + existing.owner().getName() + "'",
                        glyph.id().toString());
            }
            glyphs.put(glyph.id(), new OwnedEntry<>(owner, glyph));
            ownedGlyphs.add(glyph.id());
        }

        @Override
        public void close() {
            threadGuard.run();
            closeInternal(true);
        }

        private void closeInternal(boolean removeFromOwnerMap) {
            if (closed) {
                return;
            }
            closed = true;
            if (removeFromOwnerMap) {
                Set<OwnedScope> ownerScopes = owners.get(owner);
                if (ownerScopes != null) {
                    ownerScopes.remove(this);
                    if (ownerScopes.isEmpty()) {
                        owners.remove(owner);
                    }
                }
            }
            if (state == RegistrationState.OPEN) {
                for (NamespacedKey id : ownedTextures) {
                    textures.remove(id);
                }
                for (NamespacedKey id : ownedModels) {
                    models.remove(id);
                    modelReferences.remove(id);
                }
                for (NamespacedKey id : ownedGlyphs) {
                    glyphs.remove(id);
                }
            }
            ownedTextures.clear();
            ownedModels.clear();
            ownedGlyphs.clear();
        }

        private void markClosed() {
            closed = true;
            ownedTextures.clear();
            ownedModels.clear();
            ownedGlyphs.clear();
        }

        private void requireActiveScope() {
            if (closed) {
                throw new IllegalStateException("Asset registration scope is closed for plugin " + owner.getName());
            }
            requireOpen();
        }
    }
}
