package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.NamespacedKeys;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class BukkitItemIdentityStore implements ItemIdentityStore {
    private static final int SCHEMA_VERSION = 1;

    private final NamespacedKey schemaKey;
    private final NamespacedKey typeKey;
    private final NamespacedKey instanceKey;

    public BukkitItemIdentityStore(Plugin plugin) {
        schemaKey = new NamespacedKey(plugin, "item-schema");
        typeKey = new NamespacedKey(plugin, "item-type");
        instanceKey = new NamespacedKey(plugin, "item-instance");
    }

    @Override
    public void write(ItemStack item, ItemIdentity identity) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            throw new IllegalArgumentException("Cannot store identity on " + item.getType());
        }
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(schemaKey, PersistentDataType.INTEGER, SCHEMA_VERSION);
        data.set(typeKey, PersistentDataType.STRING, identity.type().toString());
        identity.instanceId().ifPresentOrElse(
                id -> data.set(instanceKey, PersistentDataType.STRING, id.toString()),
                () -> data.remove(instanceKey));
        if (!item.setItemMeta(meta)) {
            throw new IllegalArgumentException("Cannot apply identity metadata to " + item.getType());
        }
    }

    @Override
    public Optional<ItemIdentity> read(ItemStack item) {
        if (!item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        if (!data.has(schemaKey) && !data.has(typeKey) && !data.has(instanceKey)) {
            return Optional.empty();
        }
        int version = required(data, schemaKey, PersistentDataType.INTEGER);
        if (version != SCHEMA_VERSION) {
            throw invalid(schemaKey, "unsupported version " + version);
        }
        String storedType = required(data, typeKey, PersistentDataType.STRING);
        NamespacedKey type;
        try {
            type = NamespacedKeys.parse(storedType);
        } catch (IllegalArgumentException failure) {
            throw invalid(typeKey, failure.getMessage());
        }
        return Optional.of(new ItemIdentity(type, readInstance(data)));
    }

    private Optional<UUID> readInstance(PersistentDataContainer data) {
        if (!data.has(instanceKey)) {
            return Optional.empty();
        }
        String storedId = required(data, instanceKey, PersistentDataType.STRING);
        try {
            UUID id = UUID.fromString(storedId);
            if (id.toString().equalsIgnoreCase(storedId)) {
                return Optional.of(id);
            }
        } catch (IllegalArgumentException ignored) {
            // Report the PDC key for either form of invalid UUID.
        }
        throw invalid(instanceKey, "expected a UUID, found '" + storedId + "'");
    }

    private static <T> T required(PersistentDataContainer data, NamespacedKey key, PersistentDataType<T, T> type) {
        if (!data.has(key, type)) {
            throw invalid(key, "expected a stored " + type.getPrimitiveType().getSimpleName());
        }
        return data.get(key, type);
    }

    private static IllegalArgumentException invalid(NamespacedKey key, String detail) {
        return new IllegalArgumentException("Invalid item identity at " + key + ": " + detail);
    }
}
