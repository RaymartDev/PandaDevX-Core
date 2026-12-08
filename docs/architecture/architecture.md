# PandaCore — Architecture

The `0.2.0` release completes the M1 Bukkit runtime, including shared text and item identity. See the [MVP](../mvp/MVP.md) for the remaining scope and release gates.

## 1. Principles

Modular monolith; ports and adapters at platform, protocol and persistence boundaries. Plain Java and constructor injection. Prefer Bukkit for ordinary gameplay, PacketEvents for protocol-specific behavior, and client-side rendering where safe. Keep public contracts narrow and stable; introduce abstractions only when a real requirement warrants them.

## 2. Modules and packaging

```text
panda-core/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml
├── core-api/       # Public service contracts and DTOs
├── core-common/    # Internal pure Java helpers
├── core-platform/  # Bukkit implementation and Paper capability adapters
├── core-runtime/   # Engines, orchestration and adapters
├── core-plugin/    # JavaPlugin entry point and final packaging
└── docs/
```

```mermaid
graph TD
    Consumer[Consumer plugin] -->|compileOnly| API[core-api]
    Plugin[core-plugin] --> Runtime[core-runtime]
    Plugin --> Platform[core-platform]
    Runtime --> API
    Runtime --> Common[core-common]
    Runtime --> Platform
    Platform --> API
    Platform --> Common
    Runtime --> PE[PacketEvents adapter]
    Runtime --> DB[SQLite JDBC adapter]
    Platform --> Bukkit[Bukkit / Paper]
```

`core-plugin` is the composition root. Package internal modules and appropriate private dependencies into one PandaCore JAR; keep Bukkit and PacketEvents provided at runtime. Publish the API separately, and never shade duplicate Core API classes into consumers. Relocate bundled private libraries where appropriate and test Spigot classloading. Engine packages remain in `core-runtime` until independent Gradle modules are justified.

## 3. Package responsibilities

Base namespace: `dev.pandadevx.core` (proposed).

| Package | Responsibilities |
|---|---|
| `api` | Service facade, public interfaces, immutable definitions, handles and events |
| `runtime` | Service composition, lifecycle, owner registry |
| `platform` | Platform detection, scheduler, inventory/text adapters, capability checks |
| `packet` | PacketEvents adapter, metadata codecs, listener management, counters |
| `entity` | Virtual display renderer, viewer tracker, ID allocator, passenger coordinator, transforms |
| `asset` | Registry, glyph allocator, pack compiler, validation, delivery status |
| `item` | Item registry, builder, model binding, PDC and serialization |
| `gui` | Layout, session manager, slot policy, glyph rendering and event routing |
| `storage` | SQLite connection lifecycle, transaction executor, migrations and codecs |
| `integration` | Optional provider contracts and discovery |
| `diagnostics` | Health, counters, resource ownership and timing snapshots |

Dependencies should flow from orchestration to service contracts and adapters. Avoid cyclic engine dependencies. Diagnostics observes services without becoming a mandatory dependency of their business logic.

## 4. Public API and lifecycle

The published `dev.pandadevx.core.api.PandaCore` interface supports discovery and exposes `scheduler()`, `text()`, `itemIdentity()`, `virtualDisplays()`, `assets()`, and `items()`. The other methods below illustrate planned contracts.

```java
public interface PandaCore {
    ItemService items();
    EntityService entities();
    AssetService assets();
    GuiService gui();
    StorageService storage();
    SchedulerService scheduler();
    TextService text();
    ItemIdentityStore itemIdentity();
    IntegrationService integrations();
    DiagnosticsService diagnostics();
}
```

Expose domain operations rather than generic packet objects; low-level packet wrappers remain internal unless a concrete public use case requires an independent contract. Consumers declare `depend: [PandaCore]`, compile against `core-api`, and retrieve `PandaCore` through Bukkit ServicesManager. Use explicit plugin ownership or registration handles for resources; do not rely on global mutable singletons.

Startup: validate dependencies and configuration → detect capabilities → initialize scheduler/storage → initialize asset, item, GUI and entity services → register listeners → publish API. Asset registration occurs in an explicit startup window, with compilation after contributors register. Shutdown reverses dependencies: reject new operations, close sessions, remove virtual displays, unregister listeners/services, cancel tasks, drain bounded storage work and close resources. Roll back partially initialized services on failure. No server-wide `/reload` support promised.

The Bukkit scheduler adapter uses a single worker and a bounded waiting queue shared by all scopes. Each scope belongs to an enabled Bukkit plugin and tracks its own tasks and listener registrations. Open, submit, register and close on the server thread. Results and failures return to that thread through Bukkit's scheduler. Scope closure removes queued work, requests interruption of running work and discards late completions. Plugin disable closes its scopes automatically. PandaCore closes the scheduler before withdrawing the service.

Send a trusted MiniMessage template and pass user-provided values as literal placeholders. The Bukkit text adapter converts the parsed component for the component message API shared by Paper and Spigot. The plugin bundles and relocates its Adventure and Gson dependencies. Callers use Bukkit and Java types through the public API.

Item identity uses an explicit namespaced type and an optional UUID. The Bukkit adapter updates those fields and the schema version in the item's persistent data container (PDC). Reads distinguish ordinary items from malformed identity and name the failing field. Other item metadata stays on the stack.

## 5. Packet and virtual entity design

PacketEvents is the sole required packet library. ProtocolLib is not required; coexistence with it should be validated.

The runtime packet adapter accepts partial item and scale updates for known ItemDisplay targets on Minecraft Java 1.21.11. Registration and submission run on the server thread. Each listener scope matches the viewer UUID and display entity ID captured there. Packet callbacks receive immutable values, and a replacement preserves metadata fields outside the update. Owner closure removes that scope's registrations. Runtime rollback and shutdown unregister the adapter's PacketEvents listener. Four fixed counters track submissions, observations, modifications and cancellations.

```mermaid
graph LR
    Request[Attachment request] --> Manager[Attachment manager]
    Manager --> Tracker[Viewer tracker]
    Manager --> Pose[Pose resolver]
    Tracker --> Renderer[Virtual ItemDisplay renderer]
    Pose --> Renderer
    Renderer --> Passenger[Passenger coordinator]
    Passenger --> Adapter[PacketEvents adapter]
    Adapter --> Client[Vanilla client]
```

Track logical attachment IDs separately from protocol entity IDs. Maintain per-viewer spawn state and safe ID allocation with collision handling. Observe tracking transitions, spawn only for eligible viewers, then send metadata and passenger information in correct order. Despawn on untracking or cleanup. Preserve existing passenger relationships when modifying packets; avoid sending stale merged passenger lists. Reconcile tracking on join, respawn, world change and teleport.

The S3.3 facade grants eligibility by viewer UUID inside a plugin-owned display scope. One server-thread task reconciles up to 256 eligible display and viewer pairs per tick against Bukkit's subject tracker. Join and teleport changes appear when the tracker updates. Quit, world change and respawn discard the viewer's existing spawn state. Each spawn belongs to the captured packet connection and reserves a fresh ID from the server counter. Allocation checks existing server entities and the viewer's active virtual IDs before sending spawn and metadata. Owner disable and runtime shutdown release the corresponding displays.

Preferred experimental renderer: virtual ItemDisplay as a client-side passenger. Movement following may reduce positional packets, but body yaw, pose and other transitions require validation and possible updates. Use dirty flags, cached transforms and centralized bounded work. Keep real ItemDisplay as a reference/fallback backend; a virtual movement renderer can be introduced if passenger behavior is unsuitable. Do not promise first-person-only hiding without client validation; perspective is not generally reported to the server.

The S3.4 attachment implementation uses the client-mounted virtual passenger renderer as the sole pose-aware attachment path in `VirtualDisplayService`, with `WearerVisibility` (`HIDDEN` default, `PITCH_CULLED`, `ALWAYS`) controlling whether `viewer == subject` receives a spawn. It computes a pose-aware transform once per logical attachment per tick and compares it with the last transform sent to each viewer. On spawn it sends entity spawn and initial metadata without interpolation, then appends the virtual ID to the viewer's current carrier passenger list (seeded from Bukkit on first mount and merged on the viewer's packet event loop). Subsequent transform updates include 1-tick interpolation (`INTERPOLATION_DELAY = 0`, `INTERPOLATION_DURATION = 1`). All poses derive yaw from the synced Bukkit look yaw (`Location#getYaw()`), avoiding server-side `yBodyRot` drift and NMS reflection, with clamped look pitch for swimming and Elytra flight (`FALL_FLYING`). [S3.4 decision](../brain/decisions.md) · [S3.4 verification](../brain/verification.md#s34-attachment-renderer)

The plugin selects a display metadata codec and player attachment geometry when it enables. `runtime.minecraft.v1_21_11` owns the metadata layout, torso-yaw mapping and the client-side passenger origin rule for the pinned version. The transport checks the configured server and client pair before handling display packets. A transport constructed independently can defer this selection until it starts. Keep shared tracking and packet lifecycle in their existing adapters. [Version adapter verification](../brain/verification.md#s34-version-adapter-regression)

## 6. Assets and custom items

Asset definitions use namespaced identifiers, e.g. `example:model/traveler`. Registry validates paths, references, collisions and ownership. Persist glyph allocation mappings deterministically; avoid reallocating existing characters when contributors change. Version-specific pack compiler emits valid item model definitions, PNGs, font providers and spacing glyphs into a ZIP, computes SHA-1 and produces an immutable manifest. Validate paths against traversal and reject unsafe or conflicting entries.

The S4.1 implementation exposes `AssetService` on `PandaCore#assets()` with an explicit `OPEN` → `SEALED` → `CLOSED` startup registration window, plugin-owned scopes that release pending entries on `PluginDisableEvent`, and automatic sealing on `ServerLoadEvent`. `AssetKeys` enforces resource-location syntax and rejects path traversal across texture, model, glyph, and model JSON `parent`/`textures` references. On `seal()`, cross-references and parent cycles are validated atomically before allocating BMP PUA codepoints (`U+E000..U+F7FF`) and persisting them atomically to `<dataFolder>/assets/glyph-allocations.json` (`schemaVersion: 1`).

The S4.2 compiler (`ResourcePackCompiler` + `PackBuildService`) compiles sealed snapshots off the server thread via a plugin-owned `TaskScope` into content-addressed `STORED` ZIPs (`<dataFolder>/pack/pandacore-<sha1>.zip`) using `runtime.minecraft.v1_21_11.ResourcePackFormat` (`pack_format: 75`, `min_format`/`max_format: [75, 0]`, `assets/<ns>/items/<path>.json`, bitmap fonts, and `U+F800..U+F81A` spacing glyphs). Structural PNG and cross-reference validation run before writing via atomic temp-file move, and generation tracking discards superseded or post-close completions without mutating prior revisions. [Assets memory](../brain/assets.md)

Pack delivery uses an externally hosted URL and matching hash for the compiled revision. Track client status by revision; fall back to vanilla items/GUI where feasible. Do not overwrite unrelated packs or global vanilla textures. External asset providers are future adapters.

The S4.3 delivery service (`BukkitPackDeliveryService` + `PackDeliverySettings` in `core-platform`) validates `pack` configuration (`enabled`, `url` with optional `{sha1}` placeholder, `prompt`, `required`) at startup, sends compiled revisions additively via `Player#addResourcePack` keyed by a deterministic revision UUID (removing superseded PandaCore revisions via `Player#removeResourcePack`), filters `PlayerResourcePackStatusEvent` by UUID and pack ID, clears state on disconnect/shutdown, and exposes `activePack()`, `packState(UUID)`, `hasLoadedPack(UUID)`, and `deliverPack(Player)` through `AssetService`.

ItemService translates logical model IDs into version-appropriate Minecraft item model metadata. PDC stores namespaced type, optional UUID instance and schema version. Keep logical definitions separate from mutable ItemStacks; clone templates before returning. Serialization is versioned and tested across supported versions. PDC is identification, not proof of ownership or a security boundary.

The S4.4 implementation exposes `ItemService` on `PandaCore#items()` with plugin-owned registration scopes (`PluginDisableEvent` cleanup), immutable `ItemDefinition` records built through a fluent builder, cached defensive-copy templates, Minecraft 1.21.11 model binding isolated behind `ItemModelBinder` (`runtime.minecraft.v1_21_11.ItemModelBinding`), PDC identity backed by `ItemIdentityStore`, pack-aware vanilla fallback (`createItemFor`, `applyVisualFor`), and versioned JSON serialization (`schemaVersion: 1` via `ItemSerializer` preserving Bukkit metadata and rejecting malformed inputs by field). `VirtualDisplayService.Appearance` accepts optional custom item models (`Appearance.ofItem(ItemDefinition, ...)`) encoded via `ComponentTypes.ITEM_MODEL` patches in `ItemDisplayMetadata`, with per-viewer pack fallback in `BukkitVirtualDisplayService`.

## 7. GUI engine

Use vanilla chest menus and title font glyphs for decorative backgrounds. Align artwork to the actual slot grid, player inventory and hotbar. A GUI definition contains rows, theme, slot policies and button descriptors. Per-player sessions own mutable state, callbacks and lifecycle. Match sessions by inventory identity/holder rather than title. Route click and drag events through explicit policy; handle transfer variants and default-deny protected slots. Schedule inventory transitions on the correct thread where required by the event API. Provide readable vanilla fallback when custom assets are unavailable.

Do not simulate player inventory unnecessarily, introduce arbitrary clickable coordinates, or globally restyle the E screen. Product-specific storage transactions and ownership remain with consuming plugins.

## 8. Persistence and threading

SQLite JDBC with controlled writes, explicit transactions, migrations and a bounded executor. Keep schema ownership with each consumer through namespaced migration identifiers. Define overload and shutdown behavior explicitly; rejected or failed operations must surface errors. Do not hold transactions while waiting on main-thread callbacks. Snapshot Bukkit data safely before async serialization; return immutable results and marshal Bukkit changes back to the server thread. Use versioned codecs; no ORM required.

| Context | Allowed work |
|---|---|
| Server thread | Bukkit entity/inventory access, lifecycle state transitions, short nonblocking operations |
| Packet callback | Protocol inspection, thread-safe snapshots and bounded counters; dispatch server mutations appropriately |
| Worker executor | SQL, ZIP building, hashing, filesystem I/O and pure computation |

Never block the server thread waiting for worker futures during gameplay. Use ownership tokens or generation checks to discard stale asynchronous completions after session closure or shutdown.

## 9. Configuration and diagnostics

At enable, the plugin reads the YAML file into immutable runtime settings after checking PacketEvents and before constructing the runtime. The runtime owns these settings for one enable cycle. The plugin logger reports the effective worker queue capacity on success and the file and key or parser location on configuration failure. [Operator settings](../../README.md#runtime-configuration)

Suggested configuration areas: `pack`, `rendering`, `storage`, `diagnostics`. Validate configuration at startup and fail with actionable messages. Track counts of active attachments, viewers, sessions, packet deliveries and queued database operations. Rate-limit debug logging; do not log packet payloads or sensitive data by default. Optional integrations register only when compatible providers are present; unavailable capabilities disable corresponding features rather than destabilizing Core.

## 10. Build and compatibility strategy

Use Gradle Kotlin DSL and pinned dependencies, JUnit 5 for pure logic and compatible mock tests where useful. Run CI builds and real server smoke checks. Select a modern Minecraft version, its required Java version, and compatible PacketEvents release before coding; pin and document exact versions after verification. Standard `plugin.yml` with the actual PacketEvents plugin name verified from its artifact. Use common Bukkit APIs and isolate Paper-only capabilities; verify both platforms, not merely compilation.

Internal alpha outputs: one PandaCore plugin JAR and separate API JAR. Follow the [PandaCore versioning rules](../rules/rules.md#versioning) and maintain API compatibility notes and architectural decision records. Do not guarantee packet compatibility, resource pack compatibility or performance across untested releases.

## 11. Architecture decisions

| Decision | Rationale |
|---|---|
| Modular monolith | Simple deployment and clear internal boundaries |
| PacketEvents external dependency | One shared protocol implementation, simpler updates |
| Virtual display renderer with baseline | Minimize server entity overhead while measuring network/client tradeoffs |
| Own asset registry | Consistent assets and no mandatory paid pack provider |
| SQLite first | Simple local persistence without remote service requirements |
| Separate public API | Prevent internal coupling and classloader duplication |
| No speculative engines | Evolve contracts against actual consumer needs |

The exact versions, virtual passenger feasibility, pack overlay behavior across client versions, and measured performance remain implementation validation items, not established guarantees.
