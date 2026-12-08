package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import dev.pandadevx.core.api.AssetKeys;
import dev.pandadevx.core.runtime.item.ItemModelBinder;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Binds logical model IDs to Minecraft Java Edition 1.21.11's {@code minecraft:item_model} item component through
 * Bukkit's {@link ItemMeta#setItemModel(NamespacedKey)} API.
 */
public final class ItemModelBinding implements ItemModelBinder {
    @Override
    public String minecraftVersion() {
        return "1.21.11";
    }

    @Override
    public void bind(ItemStack item, NamespacedKey modelId) {
        Objects.requireNonNull(item, "item");
        if (modelId != null) {
            AssetKeys.requireSafe(modelId, "modelId");
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            throw new IllegalArgumentException("Cannot bind item model on " + item.getType());
        }
        meta.setItemModel(modelId);
        if (!item.setItemMeta(meta)) {
            throw new IllegalArgumentException("Cannot apply item model metadata to " + item.getType());
        }
    }

    @Override
    public Optional<NamespacedKey> read(ItemStack item) {
        Objects.requireNonNull(item, "item");
        if (!item.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasItemModel()) {
            return Optional.empty();
        }
        return Optional.ofNullable(meta.getItemModel());
    }
}
