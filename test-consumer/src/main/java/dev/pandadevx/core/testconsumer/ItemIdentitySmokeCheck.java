package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.NamespacedKeys;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

final class ItemIdentitySmokeCheck {
    private final NamespacedKey unrelatedKey;
    private final ItemIdentityStore store;

    ItemIdentitySmokeCheck(Plugin consumer, ItemIdentityStore store) {
        unrelatedKey = new NamespacedKey(consumer, "unrelated");
        this.store = store;
    }

    void run() {
        for (String invalid : List.of("wand", ":wand", "example:", "Example:wand", "example:bad key", "a:b:c")) {
            expectInvalid(invalid, () -> NamespacedKeys.parse(invalid));
        }

        ItemStack item = new ItemStack(Material.STICK);
        require(store.read(item).isEmpty(), "Ordinary item has an identity");

        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("Original");
        meta.setLore(List.of("Smoke check lore"));
        meta.getPersistentDataContainer().set(unrelatedKey, PersistentDataType.STRING, "keep");
        item.setItemMeta(meta);
        require(store.read(item).isEmpty(), "Unrelated metadata created an identity");

        NamespacedKey type = NamespacedKeys.parse("example:tools/wand");
        ItemIdentity individual = new ItemIdentity(type, Optional.of(UUID.randomUUID()));
        store.write(item, individual);
        require(store.read(item).equals(Optional.of(individual)), "Type or UUID failed to round-trip");

        meta = item.getItemMeta();
        require("Original".equals(meta.getDisplayName()), "Identity write changed the display name");
        require(List.of("Smoke check lore").equals(meta.getLore()), "Identity write changed lore");
        require("keep".equals(meta.getPersistentDataContainer().get(unrelatedKey, PersistentDataType.STRING)),
                "Identity write changed unrelated persistent data");
        meta.setDisplayName("Renamed wand");
        item.setItemMeta(meta);
        require(store.read(item).equals(Optional.of(individual)), "Rename changed the identity");

        ItemIdentity typeOnly = new ItemIdentity(type, Optional.empty());
        store.write(item, typeOnly);
        require(store.read(item).equals(Optional.of(typeOnly)), "Type-only write retained the old UUID");

        NamespacedKey instanceKey = NamespacedKeys.parse("pandacore:item-instance");
        NamespacedKey typeKey = NamespacedKeys.parse("pandacore:item-type");
        NamespacedKey schemaKey = NamespacedKeys.parse("pandacore:item-schema");
        meta = item.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(instanceKey, PersistentDataType.STRING, "1-1-1-1-1");
        item.setItemMeta(meta);
        expectInvalid(instanceKey.toString(), () -> store.read(item));
        data.remove(instanceKey);

        data.set(typeKey, PersistentDataType.INTEGER, 5);
        item.setItemMeta(meta);
        expectInvalid(typeKey.toString(), () -> store.read(item));
        data.set(typeKey, PersistentDataType.STRING, "missing_namespace");
        item.setItemMeta(meta);
        expectInvalid(typeKey.toString(), () -> store.read(item));

        data.set(typeKey, PersistentDataType.STRING, type.toString());
        data.set(schemaKey, PersistentDataType.INTEGER, 99);
        item.setItemMeta(meta);
        expectInvalid(schemaKey.toString(), () -> store.read(item));
    }

    private static void require(boolean condition, String failure) {
        if (!condition) {
            throw new IllegalStateException(failure);
        }
    }

    private static void expectInvalid(String field, Runnable check) {
        try {
            check.run();
        } catch (IllegalArgumentException failure) {
            require(failure.getMessage().contains(field), "Failure did not identify " + field);
            return;
        }
        throw new IllegalStateException("Expected validation to fail for " + field);
    }
}
