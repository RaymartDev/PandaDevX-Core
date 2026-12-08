# Runtime, Config, Scheduler, Text & Item Identity Memory (M1)

Compact subsystem memory for Sprint 2 (`0.1.1`–`0.2.0`, `CORE-01` & `CORE-02`). Read this before changing plugin startup/shutdown, `config.yml` validation, `SchedulerService`, `TextService`, or `ItemIdentityStore`.

## Lifecycle & service discovery (`CORE-01`)

- **Entry point**: [PandaCorePlugin.java](../../core-plugin/src/main/java/dev/pandadevx/core/plugin/PandaCorePlugin.java).
  - Startup order: verify exact enabled PacketEvents version (`packetevents.version`) → `saveDefaultConfig()` → load & validate `config.yml` → construct services → `runtime.start(...)` (register cleanup as each resource is acquired) → publish `PandaCore` via Bukkit `ServicesManager` last.
  - Shutdown / rollback: [PandaCoreRuntime.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/PandaCoreRuntime.java) drains its `Deque<Runnable>` cleanup stack in reverse acquisition order, continuing past cleanup failures and attaching suppressed exceptions. Scheduler closes before withdrawing the Bukkit service provider.
- **Public facade**: [PandaCore.java](../../core-api/src/main/java/dev/pandadevx/core/api/PandaCore.java) exposes `scheduler()`, `text()`, `itemIdentity()`, `virtualDisplays()`, `assets()`, and `items()`.

## Configuration (`0.1.2`)

- [RuntimeConfigLoader.java](../../core-plugin/src/main/java/dev/pandadevx/core/plugin/RuntimeConfigLoader.java) + [RuntimeSettings.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/RuntimeSettings.java).
- Reads raw YAML values via Bukkit's throwing parser so quoted strings are not coerced into integers.
- Current setting: `worker.queue-capacity` (integer, inclusive `1..4096`, default `256`). Failures report the file path and offending key or YAML parser location before runtime construction.

## Owner-scoped scheduling (`0.1.3`)

- Contracts: [SchedulerService.java](../../core-api/src/main/java/dev/pandadevx/core/api/SchedulerService.java), [TaskScope.java](../../core-api/src/main/java/dev/pandadevx/core/api/TaskScope.java).
- Implementation: [BukkitSchedulerService.java](../../core-platform/src/main/java/dev/pandadevx/core/platform/BukkitSchedulerService.java).
- Single background worker + bounded waiting queue (`workerQueueCapacity`).
- Each `TaskScope` belongs to an enabled plugin and owns its delayed server-thread callbacks, Bukkit listeners, and async worker jobs. Scope closure or `PluginDisableEvent` cancels pending work, interrupts running work, unregisters listeners, and discards late completions.
- Tested with MockBukkit in [BukkitSchedulerServiceTest.java](../../core-platform/src/test/java/dev/pandadevx/core/platform/BukkitSchedulerServiceTest.java).

## Shared text & item identity (`0.1.4`)

- **Text**: [TextService.java](../../core-api/src/main/java/dev/pandadevx/core/api/TextService.java) / [BukkitTextService.java](../../core-platform/src/main/java/dev/pandadevx/core/platform/BukkitTextService.java) — parses trusted MiniMessage templates with unparsed literal placeholders for user input; delivers through the Paper/Spigot-shared component message API using bundled & relocated Adventure 4.26.1 + Gson 2.13.2.
- **Item identity**: [ItemIdentityStore.java](../../core-api/src/main/java/dev/pandadevx/core/api/ItemIdentityStore.java), [ItemIdentity.java](../../core-api/src/main/java/dev/pandadevx/core/api/ItemIdentity.java), [NamespacedKeys.java](../../core-api/src/main/java/dev/pandadevx/core/api/NamespacedKeys.java), [BukkitItemIdentityStore.java](../../core-platform/src/main/java/dev/pandadevx/core/platform/BukkitItemIdentityStore.java).
  - PDC keys: `pandacore:item-schema` (version `1`), `pandacore:item-type` (canonical `namespace:path`), `pandacore:item-instance` (optional UUID; removed on type-only rewrite).
  - Survives anvil renames, preserves unrelated item metadata/PDC, and rejects partial/malformed identity records with field-specific errors.
