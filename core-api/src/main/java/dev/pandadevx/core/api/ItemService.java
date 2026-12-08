package dev.pandadevx.core.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Custom item registry, version-isolated model binding, PDC identity integration, and versioned serialization.
 * All operations run on the Bukkit server thread.
 */
public interface ItemService {
    int SERIALIZATION_SCHEMA_VERSION = 1;

    /** Opens a registration scope owned by the given enabled plugin. Closes automatically when the owner disables. */
    Scope openScope(Plugin owner);

    /** Returns the immutable definition for a registered custom item ID, or empty if unregistered. */
    Optional<ItemDefinition> definition(NamespacedKey id);

    /** Returns an unmodifiable, deterministically ordered view of all currently registered item definitions. */
    Map<NamespacedKey, ItemDefinition> definitions();

    /**
     * Returns a fresh defensive-copy template {@link ItemStack} for the registered item with type-only PDC identity
     * and its bound logical model (if configured).
     */
    ItemStack createTemplate(NamespacedKey id);

    /**
     * Returns a fresh defensive-copy {@link ItemStack} for the registered item. Assigns a random instance UUID when
     * {@link ItemDefinition#uniqueInstance()} is {@code true}, or type-only identity otherwise.
     */
    ItemStack createItem(NamespacedKey id);

    /**
     * Returns a fresh defensive-copy {@link ItemStack} with the given stack amount ({@code >= 1}).
     * Rejects amounts greater than 1 for items marked {@link ItemDefinition#uniqueInstance()}.
     */
    ItemStack createItem(NamespacedKey id, int amount);

    /** Returns a fresh defensive-copy {@link ItemStack} tagged with the given explicit instance UUID. */
    ItemStack createItem(NamespacedKey id, UUID instanceId);

    /**
     * Returns a fresh defensive-copy {@link ItemStack} with full metadata and PDC identity intact, without binding
     * a custom (non-{@code minecraft:}) item model so clients without the pack see the clean vanilla base item.
     */
    ItemStack createVanillaFallback(NamespacedKey id);

    /** Returns a vanilla fallback {@link ItemStack} tagged with the given explicit instance UUID. */
    ItemStack createVanillaFallback(NamespacedKey id, UUID instanceId);

    /**
     * Returns a custom-modeled {@link ItemStack} if the player has loaded the active resource pack (or the item uses
     * no custom model), or a clean vanilla fallback stack otherwise.
     */
    ItemStack createItemFor(UUID playerId, NamespacedKey id);

    /** Same as {@link #createItemFor(UUID, NamespacedKey)} with an explicit instance UUID. */
    ItemStack createItemFor(UUID playerId, NamespacedKey id, UUID instanceId);

    /**
     * Updates a registered custom item's bound model in place according to whether the player has loaded the active
     * resource pack, preserving display name (including anvil renames), lore, PDC identity, and unrelated metadata.
     * Returns {@code true} if the stack belongs to a registered custom item, or {@code false} otherwise.
     */
    boolean applyVisualFor(ItemStack item, UUID playerId);

    /** Reads PandaCore PDC identity from an item stack, or empty if unmarked. Throws on malformed identity. */
    Optional<ItemIdentity> identify(ItemStack item);

    /** Returns the registered {@link ItemDefinition} matching the item's PDC type, or empty if unmarked/unknown. */
    Optional<ItemDefinition> definitionOf(ItemStack item);

    /** Returns {@code true} if the stack carries valid PandaCore identity for the given item ID. */
    boolean isRegisteredItem(ItemStack item, NamespacedKey id);

    /** Reads the currently bound Minecraft item model ID via the active version adapter, if any. */
    Optional<NamespacedKey> boundModel(ItemStack item);

    /**
     * Serializes an item stack into a versioned JSON payload ({@code schemaVersion = 1}) preserving PandaCore
     * identity, bound model, display name, lore, item flags, and Bukkit metadata.
     */
    String serialize(ItemStack item);

    /**
     * Deserializes a versioned JSON item payload back into a fresh {@link ItemStack}.
     * Rejects malformed or unsupported payloads with an {@link IllegalArgumentException} naming the offending field.
     */
    ItemStack deserialize(String serialized);

    /** Starts a fluent builder for an immutable {@link ItemDefinition}. */
    static ItemDefinition.Builder builder(NamespacedKey id, Material baseMaterial) {
        return ItemDefinition.builder(id, baseMaterial);
    }

    interface Scope extends AutoCloseable {
        /** Registers a custom item definition under this plugin-owned scope. Rejects duplicate IDs. */
        ItemDefinition register(ItemDefinition definition);

        @Override
        void close();
    }

    /** Immutable logical definition of a registered custom item. */
    record ItemDefinition(NamespacedKey id,
                          Material baseMaterial,
                          Optional<NamespacedKey> modelId,
                          Optional<String> displayName,
                          List<String> lore,
                          boolean unbreakable,
                          Optional<Boolean> enchantmentGlintOverride,
                          boolean uniqueInstance) {
        @SuppressWarnings("deprecation") // Shared by the pinned Paper and Spigot Material APIs.
        public ItemDefinition {
            AssetKeys.requireSafe(id, "item id");
            Objects.requireNonNull(baseMaterial, "baseMaterial");
            if (baseMaterial.isLegacy() || !baseMaterial.isItem() || baseMaterial.isAir()) {
                throw new IllegalArgumentException("Item baseMaterial must be a vanilla item: " + baseMaterial);
            }
            Objects.requireNonNull(modelId, "modelId");
            modelId.ifPresent(key -> AssetKeys.requireSafe(key, "modelId"));
            Objects.requireNonNull(displayName, "displayName");
            if (displayName.isPresent() && displayName.get().isBlank()) {
                throw new IllegalArgumentException("Item displayName must not be blank");
            }
            Objects.requireNonNull(lore, "lore");
            for (int i = 0; i < lore.size(); i++) {
                if (lore.get(i) == null) {
                    throw new IllegalArgumentException("Item lore line at index " + i + " must not be null");
                }
            }
            lore = List.copyOf(lore);
            Objects.requireNonNull(enchantmentGlintOverride, "enchantmentGlintOverride");
        }

        public static Builder builder(NamespacedKey id, Material baseMaterial) {
            return new Builder(id, baseMaterial);
        }

        /** Fluent builder for {@link ItemDefinition}. */
        public static final class Builder {
            private final NamespacedKey id;
            private final Material baseMaterial;
            private NamespacedKey modelId;
            private String displayName;
            private final List<String> lore = new ArrayList<>();
            private boolean unbreakable;
            private Boolean enchantmentGlintOverride;
            private boolean uniqueInstance;

            @SuppressWarnings("deprecation") // Shared by the pinned Paper and Spigot Material APIs.
            private Builder(NamespacedKey id, Material baseMaterial) {
                this.id = AssetKeys.requireSafe(id, "item id");
                this.baseMaterial = Objects.requireNonNull(baseMaterial, "baseMaterial");
                if (baseMaterial.isLegacy() || !baseMaterial.isItem() || baseMaterial.isAir()) {
                    throw new IllegalArgumentException("Item baseMaterial must be a vanilla item: " + baseMaterial);
                }
            }

            public Builder modelId(NamespacedKey modelId) {
                this.modelId = modelId == null ? null : AssetKeys.requireSafe(modelId, "modelId");
                return this;
            }

            public Builder modelId(String modelId) {
                this.modelId = modelId == null ? null : AssetKeys.requireSafe(NamespacedKeys.parse(modelId), "modelId");
                return this;
            }

            public Builder displayName(String displayName) {
                if (displayName != null && displayName.isBlank()) {
                    throw new IllegalArgumentException("Item displayName must not be blank");
                }
                this.displayName = displayName;
                return this;
            }

            public Builder lore(List<String> lines) {
                Objects.requireNonNull(lines, "lore");
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i) == null) {
                        throw new IllegalArgumentException("Item lore line at index " + i + " must not be null");
                    }
                }
                lore.clear();
                lore.addAll(lines);
                return this;
            }

            public Builder addLore(String line) {
                Objects.requireNonNull(line, "lore line");
                lore.add(line);
                return this;
            }

            public Builder unbreakable(boolean unbreakable) {
                this.unbreakable = unbreakable;
                return this;
            }

            public Builder enchantmentGlint(Boolean enchantmentGlintOverride) {
                this.enchantmentGlintOverride = enchantmentGlintOverride;
                return this;
            }

            public Builder uniqueInstance(boolean uniqueInstance) {
                this.uniqueInstance = uniqueInstance;
                return this;
            }

            public ItemDefinition build() {
                return new ItemDefinition(
                        id,
                        baseMaterial,
                        Optional.ofNullable(modelId),
                        Optional.ofNullable(displayName),
                        lore,
                        unbreakable,
                        Optional.ofNullable(enchantmentGlintOverride),
                        uniqueInstance);
            }
        }
    }
}
