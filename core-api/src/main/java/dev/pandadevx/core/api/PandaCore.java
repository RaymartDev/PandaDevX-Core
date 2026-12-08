package dev.pandadevx.core.api;

/** Service published through Bukkit once PandaCore has initialized. */
public interface PandaCore {
    SchedulerService scheduler();

    TextService text();

    ItemIdentityStore itemIdentity();

    VirtualDisplayService virtualDisplays();

    AssetService assets();

    ItemService items();
}
