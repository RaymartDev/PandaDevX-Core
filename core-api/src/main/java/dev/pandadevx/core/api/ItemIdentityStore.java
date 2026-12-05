package dev.pandadevx.core.api;

import java.util.Optional;
import org.bukkit.inventory.ItemStack;

/** Reads and writes item identity through Bukkit metadata on the server thread. */
public interface ItemIdentityStore {
    /** Updates identity in place and preserves other metadata. An empty instance ID clears the old one. */
    void write(ItemStack item, ItemIdentity identity);

    /** Returns empty for an unmarked item or throws IllegalArgumentException for invalid identity metadata. */
    Optional<ItemIdentity> read(ItemStack item);
}
