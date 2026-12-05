package dev.pandadevx.core.api;

import org.bukkit.plugin.Plugin;

/** Opens independent scopes for a plugin's tasks and listeners. Call from the server thread. */
public interface SchedulerService {
    /** Opens a scope for an enabled plugin. Throws RejectedExecutionException during shutdown. */
    TaskScope openScope(Plugin owner);
}
