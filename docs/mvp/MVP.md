# PandaCore — MVP v0.1.0

## 1. Objective

Build a lightweight, reusable Minecraft server plugin foundation for PandaDevX. PandaCore owns infrastructure for custom items, packet-based visuals, resource packs, textured inventories and persistence. It contains no product-specific gameplay. The MVP is an internal alpha; stabilize the public API against real consumers before v1.0.0.

## 2. Technology decisions

- Java, Gradle Kotlin DSL, version catalog, JUnit 5.
- Paper-first; standard Bukkit/Spigot API and `plugin.yml` for shared functionality. Isolate Paper-only capabilities.
- PacketEvents as a required external plugin dependency; no ProtocolLib and no direct NMS unless a documented exception is necessary.
- Adventure/MiniMessage for text, with compatible implementation on Spigot; YAML for configuration.
- SQLite via JDBC; bounded asynchronous execution for database and file work.
- Select and pin one modern Minecraft Java Edition version supporting ItemDisplay, its required Java toolchain, and compatible PacketEvents version before implementation. Expand support only after real-server validation.

## 3. Functional requirements

P0 = required for the visual foundation; P1 = required before the complete internal alpha is accepted.

| ID | Priority | Deliverable | Acceptance criteria |
|---|---|---|---|
| CORE-01 | P0 | Runtime and API | Bukkit service registration, dependency checks, deterministic initialization and reverse shutdown; failures release resources. |
| CORE-02 | P0 | Shared helpers | Managed scheduler, typed YAML validation, logging, MiniMessage, namespaced keys, item/PDC helpers; tasks and listeners are owner-scoped and cancellable. |
| CORE-03 | P0 | Packet engine | Send, observe, modify and cancel relevant packets through PacketEvents; listener ownership, bounded counters and version-aware metadata encoding. |
| CORE-04 | P0 | Virtual entity engine | Spawn/destroy virtual ItemDisplay, viewer-specific visibility, safe entity IDs, transforms and tracking. No real world entity for the virtual renderer. |
| CORE-05 | P0 | Attachments | Back/head anchors, passenger-based prototype, existing passenger preservation, pose/rotation updates and cleanup; compare against real ItemDisplay baseline. |
| CORE-06 | P0 | Asset engine | Namespaced model, PNG and glyph registration, deterministic conflict checking and stable glyph allocation; compile valid version-specific ZIP and SHA-1 hash. |
| CORE-07 | P0 | Pack delivery | Configurable external hosting URL, pack status tracking per player and pack revision, vanilla fallback when unavailable or declined. |
| CORE-08 | P0 | Item engine | Fluent builder, registry, custom model binding, PDC type/instance IDs, schema version, serialization; identity survives renaming. |
| CORE-09 | P0 | GUI engine | Chest layouts (1–6 rows), glyph backgrounds aligned to real slots, themed player inventory/hotbar within the menu, buttons, pagination, editable/protected slots, session cleanup and vanilla fallback. |
| CORE-10 | P1 | Storage | SQLite connections, migrations, asynchronous transactions, bounded queue, rollback, versioned serialization and orderly shutdown. |
| CORE-11 | P1 | Diagnostics | Health and capability status, active attachments/viewers, packet counts, GUI session counts, DB queue metrics; optional integration registry without third-party adapters. |

### Runtime constraints

- No per-entity repeating tasks, global per-tick player scans or redundant metadata updates.
- No blocking DB, HTTP or pack compilation on the gameplay thread.
- Bukkit world/inventory operations on the appropriate server thread; packet callbacks must not assume main-thread execution.
- Asset registration closes before compilation; rebuild explicitly, not during ordinary gameplay.
- Public service contracts do not expose PacketEvents implementation types.
- GUI artwork cannot relocate vanilla slots or add arbitrary clickable pixels. Do not override the global E inventory texture by default.
- Item IDs identify items but do not guarantee anti-duplication; product-specific transactional ownership is outside Core.

## 4. Implementation milestones

1. **M0 — Bootstrap:** initialize Gradle modules, version matrix, CI, plugin metadata and minimal loading JAR. Record architectural decisions.
2. **M1 — Runtime:** public API, lifecycle, configuration, logging, scheduler and ownership model.
3. **M2 — Visual transport:** PacketEvents adapter, virtual ItemDisplay lifecycle, tracking, passenger experiment, fallback renderer and cleanup.
4. **M3 — Assets and items:** registry, pack compiler, glyphs, pack delivery and item model/metadata binding.
5. **M4 — GUI:** inventory sessions, buttons, textures, slot policies and vanilla fallback.
6. **M5 — Storage and diagnostics:** SQLite, migrations, transaction boundaries, integration contract and health metrics.
7. **M6 — Validation:** automated tests, real Paper/Spigot and vanilla-client checks, comparative performance measurements, documentation and internal alpha artifact.

Each milestone must compile and pass its tests before the next starts.

## 5. Validation and release gates

- Start and stop on both selected platforms; missing/incompatible dependency fails clearly without partial initialization.
- Virtual display visible only to intended viewers; verify movement, body yaw, sneaking, swimming, gliding, teleportation, respawn, world changes, disconnect and disable.
- Verify coexistence with real passengers and other packet plugins; if virtual passengers cannot reliably preserve behavior, use the validated fallback.
- Build a deterministic pack; validate model references, glyph uniqueness, supported pack format and successful client load.
- Verify custom item metadata and serialization round-trip.
- Verify GUI alignment at multiple GUI scales; test clicks, drag, shift-click, number keys, offhand swaps, double-click and close; confirm fallback works without a pack.
- Verify persistence across restart, transaction rollback, queue saturation and shutdown.
- Compare idle baseline, real ItemDisplay, virtual movement updates and virtual passengers under controlled load. Record server MSPT/CPU, packet deliveries, memory/allocations and client FPS separately. Use identical hardware, versions, viewer counts and workload; no commercial performance claims without measured results.
- No leaked owned tasks, listeners, sessions or virtual entity state after teardown.

## 6. Out of scope

Commercial gameplay, backpack storage rules, pet AI, animated mobs, custom HUDs, MythicMobs/ModelEngine/Nexo/ItemsAdder/Oraxen adapters, MySQL/Redis, cross-server synchronization, Folia, legacy Minecraft, built-in pack hosting, license verification, web dashboard, scripting engine, hot reload and full custom NMS abstraction.

## 7. Deliverables

- `PandaCore-0.1.0.jar` (internal alpha).
- `panda-core-api-0.1.0.jar` (compile-only consumer dependency).
- Source, unit/integration tests, example API usage, compatibility matrix and benchmark report.
- Reproducible build and CI checks.
