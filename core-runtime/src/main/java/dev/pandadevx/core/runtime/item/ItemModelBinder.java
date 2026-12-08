package dev.pandadevx.core.runtime.item;

import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/** Version-isolated adapter that binds logical model IDs onto Minecraft item metadata. */
public interface ItemModelBinder {
    String minecraftVersion();

    /** Binds a logical model ID onto the item stack, or clears the custom model when {@code modelId} is null. */
    void bind(ItemStack item, NamespacedKey modelId);

    /** Reads the currently bound logical model ID from the item stack, if any. */
    Optional<NamespacedKey> read(ItemStack item);
}
