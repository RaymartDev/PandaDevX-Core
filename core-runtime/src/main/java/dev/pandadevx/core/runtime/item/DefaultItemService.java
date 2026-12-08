package dev.pandadevx.core.runtime.item;

import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.ItemService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

/**
 * Default server-thread {@link ItemService} implementation owning plugin-scoped custom item definitions, cached
 * defensive-copy templates, version-isolated model binding, PDC identity, pack-aware visual fallback, and versioned
 * JSON serialization.
 */
public final class DefaultItemService implements ItemService, Listener, AutoCloseable {
    private static final Comparator<NamespacedKey> KEY_ORDER = Comparator.comparing(NamespacedKey::toString);

    private final ItemIdentityStore identityStore;
    private final ItemModelBinder modelBinder;
    private final Predicate<UUID> hasLoadedPack;
    private final ItemSerializer serializer;
    private final Runnable threadGuard;

    private final Map<Plugin, Set<OwnedScope>> owners = new HashMap<>();
    private final Map<NamespacedKey, RegisteredItem> items = new TreeMap<>(KEY_ORDER);

    private Plugin hostPlugin;
    private boolean closed;

    public DefaultItemService(ItemIdentityStore identityStore,
                              ItemModelBinder modelBinder,
                              Predicate<UUID> hasLoadedPack) {
        this(identityStore, modelBinder, hasLoadedPack, DefaultItemService::requirePrimaryThread);
    }

    public DefaultItemService(ItemIdentityStore identityStore,
                              ItemModelBinder modelBinder,
                              Predicate<UUID> hasLoadedPack,
                              Runnable threadGuard) {
        this.identityStore = Objects.requireNonNull(identityStore, "identityStore");
        this.modelBinder = Objects.requireNonNull(modelBinder, "modelBinder");
        this.hasLoadedPack = Objects.requireNonNull(hasLoadedPack, "hasLoadedPack");
        this.serializer = new ItemSerializer(this.identityStore, this.modelBinder);
        this.threadGuard = Objects.requireNonNull(threadGuard, "threadGuard");
    }

    public void start(Plugin plugin, Consumer<Runnable> onClose) {
        threadGuard.run();
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(onClose, "onClose");
        if (hostPlugin != null || closed) {
            throw new IllegalStateException("ItemService is already started or closed");
        }
        hostPlugin = plugin;
        onClose.accept(this::close);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public Scope openScope(Plugin owner) {
        threadGuard.run();
        requireOpen();
        Objects.requireNonNull(owner, "owner");
        if (!owner.isEnabled()) {
            throw new IllegalStateException("Item registration requires an enabled owner plugin: " + owner.getName());
        }
        OwnedScope scope = new OwnedScope(owner);
        owners.computeIfAbsent(owner, ignored -> new HashSet<>()).add(scope);
        return scope;
    }

    @Override
    public Optional<ItemDefinition> definition(NamespacedKey id) {
        threadGuard.run();
        Objects.requireNonNull(id, "id");
        if (closed) {
            return Optional.empty();
        }
        RegisteredItem registered = items.get(id);
        return registered == null ? Optional.empty() : Optional.of(registered.definition());
    }

    @Override
    public Map<NamespacedKey, ItemDefinition> definitions() {
        threadGuard.run();
        if (closed || items.isEmpty()) {
            return Map.of();
        }
        Map<NamespacedKey, ItemDefinition> view = new LinkedHashMap<>();
        for (Map.Entry<NamespacedKey, RegisteredItem> entry : items.entrySet()) {
            view.put(entry.getKey(), entry.getValue().definition());
        }
        return Collections.unmodifiableMap(view);
    }

    @Override
    public ItemStack createTemplate(NamespacedKey id) {
        threadGuard.run();
        requireOpen();
        return requireRegistered(id).template().clone();
    }

    @Override
    public ItemStack createItem(NamespacedKey id) {
        threadGuard.run();
        requireOpen();
        RegisteredItem registered = requireRegistered(id);
        ItemStack copy = registered.template().clone();
        if (registered.definition().uniqueInstance()) {
            identityStore.write(copy, new ItemIdentity(id, Optional.of(UUID.randomUUID())));
        }
        return copy;
    }

    @Override
    public ItemStack createItem(NamespacedKey id, int amount) {
        threadGuard.run();
        requireOpen();
        if (amount < 1) {
            throw new IllegalArgumentException("Item amount must be at least 1, got " + amount);
        }
        RegisteredItem registered = requireRegistered(id);
        if (registered.definition().uniqueInstance() && amount > 1) {
            throw new IllegalArgumentException("Unique-instance item '" + id + "' cannot be created with amount "
                    + amount);
        }
        ItemStack copy = registered.template().clone();
        copy.setAmount(amount);
        if (registered.definition().uniqueInstance()) {
            identityStore.write(copy, new ItemIdentity(id, Optional.of(UUID.randomUUID())));
        }
        return copy;
    }

    @Override
    public ItemStack createItem(NamespacedKey id, UUID instanceId) {
        threadGuard.run();
        requireOpen();
        Objects.requireNonNull(instanceId, "instanceId");
        RegisteredItem registered = requireRegistered(id);
        ItemStack copy = registered.template().clone();
        identityStore.write(copy, new ItemIdentity(id, Optional.of(instanceId)));
        return copy;
    }

    @Override
    public ItemStack createVanillaFallback(NamespacedKey id) {
        threadGuard.run();
        requireOpen();
        RegisteredItem registered = requireRegistered(id);
        ItemStack copy = registered.vanillaTemplate().clone();
        if (registered.definition().uniqueInstance()) {
            identityStore.write(copy, new ItemIdentity(id, Optional.of(UUID.randomUUID())));
        }
        return copy;
    }

    @Override
    public ItemStack createVanillaFallback(NamespacedKey id, UUID instanceId) {
        threadGuard.run();
        requireOpen();
        Objects.requireNonNull(instanceId, "instanceId");
        RegisteredItem registered = requireRegistered(id);
        ItemStack copy = registered.vanillaTemplate().clone();
        identityStore.write(copy, new ItemIdentity(id, Optional.of(instanceId)));
        return copy;
    }

    @Override
    public ItemStack createItemFor(UUID playerId, NamespacedKey id) {
        threadGuard.run();
        requireOpen();
        Objects.requireNonNull(playerId, "playerId");
        RegisteredItem registered = requireRegistered(id);
        ItemStack base = shouldUseCustomModel(registered.definition(), playerId)
                ? registered.template().clone()
                : registered.vanillaTemplate().clone();
        if (registered.definition().uniqueInstance()) {
            identityStore.write(base, new ItemIdentity(id, Optional.of(UUID.randomUUID())));
        }
        return base;
    }

    @Override
    public ItemStack createItemFor(UUID playerId, NamespacedKey id, UUID instanceId) {
        threadGuard.run();
        requireOpen();
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(instanceId, "instanceId");
        RegisteredItem registered = requireRegistered(id);
        ItemStack base = shouldUseCustomModel(registered.definition(), playerId)
                ? registered.template().clone()
                : registered.vanillaTemplate().clone();
        identityStore.write(base, new ItemIdentity(id, Optional.of(instanceId)));
        return base;
    }

    @Override
    public boolean applyVisualFor(ItemStack item, UUID playerId) {
        threadGuard.run();
        requireOpen();
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(playerId, "playerId");
        Optional<ItemIdentity> identity = identityStore.read(item);
        if (identity.isEmpty()) {
            return false;
        }
        RegisteredItem registered = items.get(identity.get().type());
        if (registered == null) {
            return false;
        }
        ItemDefinition definition = registered.definition();
        NamespacedKey desiredModel = shouldUseCustomModel(definition, playerId)
                ? definition.modelId().orElse(null)
                : null;
        Optional<NamespacedKey> currentModel = modelBinder.read(item);
        if (!currentModel.equals(Optional.ofNullable(desiredModel))) {
            modelBinder.bind(item, desiredModel);
        }
        return true;
    }

    @Override
    public Optional<ItemIdentity> identify(ItemStack item) {
        threadGuard.run();
        Objects.requireNonNull(item, "item");
        return identityStore.read(item);
    }

    @Override
    public Optional<ItemDefinition> definitionOf(ItemStack item) {
        threadGuard.run();
        Objects.requireNonNull(item, "item");
        if (closed) {
            return Optional.empty();
        }
        return identityStore.read(item).flatMap(identity -> definition(identity.type()));
    }

    @Override
    public boolean isRegisteredItem(ItemStack item, NamespacedKey id) {
        threadGuard.run();
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(id, "id");
        if (closed || !items.containsKey(id)) {
            return false;
        }
        return identityStore.read(item).map(identity -> identity.type().equals(id)).orElse(false);
    }

    @Override
    public Optional<NamespacedKey> boundModel(ItemStack item) {
        threadGuard.run();
        Objects.requireNonNull(item, "item");
        return modelBinder.read(item);
    }

    @Override
    public String serialize(ItemStack item) {
        threadGuard.run();
        return serializer.serialize(item);
    }

    @Override
    public ItemStack deserialize(String serialized) {
        threadGuard.run();
        return serializer.deserialize(serialized);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOwnerDisable(PluginDisableEvent event) {
        closeOwnerScopes(event.getPlugin());
    }

    @Override
    public void close() {
        threadGuard.run();
        if (closed) {
            return;
        }
        closed = true;
        if (hostPlugin != null) {
            HandlerList.unregisterAll(this);
            hostPlugin = null;
        }
        for (Set<OwnedScope> scopes : new ArrayList<>(owners.values())) {
            for (OwnedScope scope : new ArrayList<>(scopes)) {
                scope.markClosed();
            }
        }
        owners.clear();
        items.clear();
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

    private RegisteredItem requireRegistered(NamespacedKey id) {
        Objects.requireNonNull(id, "id");
        RegisteredItem registered = items.get(id);
        if (registered == null) {
            throw new IllegalArgumentException("Unknown custom item '" + id + "'");
        }
        return registered;
    }

    private boolean shouldUseCustomModel(ItemDefinition definition, UUID playerId) {
        Optional<NamespacedKey> model = definition.modelId();
        if (model.isEmpty()) {
            return true;
        }
        if (NamespacedKey.MINECRAFT.equals(model.get().getNamespace())) {
            return true;
        }
        return hasLoadedPack.test(playerId);
    }

    private ItemStack buildTemplate(ItemDefinition definition, boolean bindCustomModel) {
        ItemStack stack = new ItemStack(definition.baseMaterial(), 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            throw new IllegalArgumentException("Material does not support item metadata: " + definition.baseMaterial());
        }
        definition.displayName().ifPresent(meta::setDisplayName);
        if (!definition.lore().isEmpty()) {
            meta.setLore(new ArrayList<>(definition.lore()));
        }
        meta.setUnbreakable(definition.unbreakable());
        definition.enchantmentGlintOverride().ifPresent(meta::setEnchantmentGlintOverride);
        if (!stack.setItemMeta(meta)) {
            throw new IllegalArgumentException("Could not apply item metadata for " + definition.id());
        }
        NamespacedKey modelToBind = null;
        if (definition.modelId().isPresent()) {
            NamespacedKey candidate = definition.modelId().get();
            if (bindCustomModel || NamespacedKey.MINECRAFT.equals(candidate.getNamespace())) {
                modelToBind = candidate;
            }
        }
        if (modelToBind != null) {
            modelBinder.bind(stack, modelToBind);
        }
        identityStore.write(stack, new ItemIdentity(definition.id(), Optional.empty()));
        return stack;
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("ItemService is closed");
        }
    }

    private static void requirePrimaryThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("ItemService operations must run on the Bukkit server thread");
        }
    }

    private record RegisteredItem(Plugin owner,
                                  ItemDefinition definition,
                                  ItemStack template,
                                  ItemStack vanillaTemplate) {}

    private final class OwnedScope implements Scope {
        private final Plugin owner;
        private final Set<NamespacedKey> ownedIds = new HashSet<>();
        private boolean scopeClosed;

        private OwnedScope(Plugin owner) {
            this.owner = owner;
        }

        @Override
        public ItemDefinition register(ItemDefinition definition) {
            threadGuard.run();
            requireActiveScope();
            Objects.requireNonNull(definition, "definition");
            NamespacedKey id = definition.id();
            RegisteredItem existing = items.get(id);
            if (existing != null) {
                throw new IllegalArgumentException("Custom item '" + id + "' is already registered by plugin '"
                        + existing.owner().getName() + "'");
            }
            ItemStack template = buildTemplate(definition, true);
            ItemStack vanillaTemplate = hasCustomModel(definition)
                    ? buildTemplate(definition, false)
                    : template;
            items.put(id, new RegisteredItem(owner, definition, template, vanillaTemplate));
            ownedIds.add(id);
            return definition;
        }

        @Override
        public void close() {
            threadGuard.run();
            closeInternal(true);
        }

        private void closeInternal(boolean removeFromOwnerMap) {
            if (scopeClosed) {
                return;
            }
            scopeClosed = true;
            if (removeFromOwnerMap) {
                Set<OwnedScope> ownerScopes = owners.get(owner);
                if (ownerScopes != null) {
                    ownerScopes.remove(this);
                    if (ownerScopes.isEmpty()) {
                        owners.remove(owner);
                    }
                }
            }
            for (NamespacedKey id : ownedIds) {
                items.remove(id);
            }
            ownedIds.clear();
        }

        private void markClosed() {
            scopeClosed = true;
            ownedIds.clear();
        }

        private void requireActiveScope() {
            if (scopeClosed) {
                throw new IllegalStateException("Item registration scope is closed for plugin " + owner.getName());
            }
            requireOpen();
        }

        private static boolean hasCustomModel(ItemDefinition definition) {
            return definition.modelId()
                    .map(key -> !NamespacedKey.MINECRAFT.equals(key.getNamespace()))
                    .orElse(false);
        }
    }
}
