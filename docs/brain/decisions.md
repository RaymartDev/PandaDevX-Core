# Implementation decisions

Use this log when a choice will affect later work, such as the supported version matrix or the dependency packaging strategy. The initial design decisions and their rationale already live in the [architecture](../architecture/architecture.md).

For each new decision, add a dated heading naming the choice. Record what was selected, why, the evidence behind it, and what would justify revisiting it. Link to the affected specification, sprint item or build file. If a later decision replaces it, link the two entries so a future contributor can trace the change.

## 2026-12-07 — Persist BMP PUA glyph allocations in versioned JSON (`U+E000..U+F7FF`)

Allocate custom bitmap font glyphs from BMP Private Use Area `U+E000..U+F7FF` (6,144 single-UTF-16 codepoints, reserving `U+F800..U+F8FF` for S4.2 spacing glyphs if needed) and persist them in `<dataFolder>/assets/glyph-allocations.json` under `schemaVersion: 1`. New unallocated glyph IDs are sorted lexicographically by `namespace:path` so fresh servers are deterministic regardless of plugin enable order, while existing allocations (including temporarily absent contributors) remain reserved so codepoints never shift when contributors change. Model JSON `parent` and `textures` references are validated on registration for syntax and path traversal and cross-checked atomically on `seal()` before persisting allocations or freezing `AssetSnapshot`. Revisit if a future release needs >6,144 glyphs or moves glyph persistence into SQLite in M5. [AssetService](../../core-api/src/main/java/dev/pandadevx/core/api/AssetService.java) · [DefaultAssetService](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/DefaultAssetService.java) · [JsonGlyphAllocationStore](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/JsonGlyphAllocationStore.java)

## 2026-12-06 — Select virtual passenger attachments with interpolation and wearer visibility policy

Select the client-mounted virtual **passenger** renderer as the single attachment renderer in `VirtualDisplayService` and remove the experimental `AttachmentRenderer` (`MOVEMENT` / `PASSENGER`) enum from the public API. Server-tick teleportation (`MOVEMENT` and the real reference display) cannot avoid trailing gaps during sprinting, falling, and Elytra flight, and generated 163–183 position packets per 10 seconds of movement versus 4 metadata packets for `PASSENGER`. [S3.4 verification](verification.md#s34-attachment-renderer)

To keep passenger attachments smooth and centered across poses and turns, encode 1-tick transform interpolation (`INTERPOLATION_DELAY = 0`, `INTERPOLATION_DURATION = 1`) on transform updates (omitted on initial spawn), and derive attachment yaw from the synced Bukkit look yaw (`Location#getYaw()`) rather than server-side NMS `yBodyRot` (which is not synced with clients and drifted onto the left/right shoulder in playtesting). Use clamped look pitch for `SWIMMING` and `FALL_FLYING`. This also removes NMS reflection from `PlayerAttachments`. Revisit if a future Minecraft client release changes `ItemDisplay` metadata indices or passenger mount height. [AttachmentFrame](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/display/AttachmentFrame.java) · [ItemDisplayMetadata](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/minecraft/v1_21_11/ItemDisplayMetadata.java)

Because vanilla Minecraft servers cannot detect first-person versus third-person (F5) camera perspective, expose `WearerVisibility` (`HIDDEN` default, `PITCH_CULLED`, `ALWAYS`) on `VirtualDisplayService.Scope#createAttachment`. `HIDDEN` guarantees zero first-person obstruction; `PITCH_CULLED` allows F5 preview at level standing/sneaking angles while hiding on steep pitch, swimming, or gliding. [VirtualDisplayService](../../core-api/src/main/java/dev/pandadevx/core/api/VirtualDisplayService.java)

Enforce the import rules from `docs/rules/rules.md` via Checkstyle (`config/checkstyle/checkstyle.xml`) and verify `core-api` has zero PacketEvents or `core-runtime` bytecode references via `:core-api:verifyApiBoundary` on every `./gradlew check`. Cache Gradle dependencies in `.github/workflows/build.yml` and scope `push` runs to `develop` and `main` to avoid Maven Central HTTP 429 failures on PRs. [Build config](../../build.gradle.kts) · [CI workflow](../../.github/workflows/build.yml)

## 2026-12-06 — Compare passenger and movement attachments on the same viewer scope

Reuse the S3.3 eligibility, connection and tracking rules for both virtual prototypes. The passenger path follows position through the client mount and sends pose and rotation changes as metadata. It changes the viewer's carrier passenger list, while the movement path sends position updates and leaves that list alone. The passenger path may affect vanilla nameplate rendering. Keep both paths selectable until the remaining pose, visibility and workload comparisons determine the renderer. Both read body yaw through the isolated Minecraft 1.21.11 mapping because Spigot's Bukkit API has no torso-yaw getter. [Packet design](../architecture/architecture.md#5-packet-and-virtual-entity-design) · [S3.4 verification](verification.md#s34-attachment-renderer)

Keep the exact metadata layout and player geometry in a versioned Java package with separate runtime contracts. Reuse PacketEvents for protocol support and entity-ID allocation. The version selector can accept another tested pair when the support matrix expands. Build dependency pins and Bukkit API declarations continue to express compile and loader requirements. [Version adapter verification](verification.md#s34-version-adapter-regression)

## 2026-12-06 — Bind virtual display spawns to the viewer connection

Keep eligibility by UUID on the logical handle and make each active spawn belong to one PacketEvents connection. Reconnection retains the eligibility grant and allocates fresh protocol and spawn UUIDs. Use the same ID counter as real entities and check each candidate against the world's existing entities and the viewer's virtual IDs. Use Bukkit's native tracker for entry and exit and a round-robin limit of 256 eligible pairs per tick. Revisit the per-tick budget with the S3.5 workload measurements. [Packet design](../architecture/architecture.md#5-packet-and-virtual-entity-design) · [S3.3 verification](verification.md#s33-per-viewer-displays)

## 2026-12-06 — Scope ItemDisplay metadata interception to a known target

PandaCore registers one PacketEvents listener per runtime enable cycle. Internal callers open a closeable scope and register against a viewer UUID and ItemDisplay entity ID captured on the server thread. Registration order determines which replacement the next callback sees. Cancellation ends dispatch for that packet. The 1.21.11 codec changes only the item or scale fields being replaced and preserves the other entries. Counters track one observation per matching packet and separate submissions from modifications and cancellations. Sample them after packet processing settles. S3.3 owns per-viewer entity identity and session teardown. [Packet design](../architecture/architecture.md#5-packet-and-virtual-entity-design)

## 2026-12-06 — Keep a real golden axe display as the attachment reference

Use a single non-persistent Bukkit `ItemDisplay` owned by the test consumer. Both anchors use a half-scale golden axe so the blade and handle make changes in orientation visible. The reference derives both anchors from the Bukkit location yaw shared by Paper and Spigot. The back anchor can sit toward the shoulder during a stationary turn while the torso catches up. Keep the item and offsets for the renderer comparisons and revisit pose and body-yaw handling in S3.4. [Reference transforms and procedure](../mvp/sprint3.md#s31-real-display-reference) · [Vanilla-client evidence](verification.md#s31-real-itemdisplay-baseline)

## 2026-12-06 — Keep MiniMessage and item identity behind Bukkit adapters

Parse trusted templates with MiniMessage and resolve dynamic values with unparsed placeholders. Bundle and relocate Adventure 4.26.1 and Gson 2.13.2 to give Paper and Spigot the same parser and avoid collisions with server-provided Adventure. Use the component message API present on both pinned servers to preserve formatting. Revisit the delivery API when adding a platform that lacks the Spigot component bridge or when a consumer needs component features the bridge cannot deliver. [Dynamic replacements](https://docs.papermc.io/adventure/minimessage/dynamic-replacements/) · [Plugin packaging](../../core-plugin/build.gradle.kts)

Store identity under `pandacore:item-schema`, `pandacore:item-type` and `pandacore:item-instance`. Use schema version `1`, a canonical `namespace:path` type string and an optional UUID string. A type-only rewrite removes the instance key. Reject partial or malformed records with a field-specific error so readers can distinguish an unmarked item from damaged identity. Revisit the schema when M3 needs a migration or extends stored identity. [Item identity store](../../core-platform/src/main/java/dev/pandadevx/core/platform/BukkitItemIdentityStore.java)

## 2026-12-06 — Exercise Bukkit scheduler behavior with MockBukkit

Use MockBukkit 4.110.0, its matching Paper 1.21.11 API build, and JUnit 6 in the `core-platform` test suite. The tests advance scheduler ticks directly and assert observable behavior such as listener delivery, scope closure and queue capacity. The existing Gradle build runs the suite on every PR. Use the Paper and Spigot smoke checks for plugin loading and actual server disable ordering, and profile representative workloads on a running server for performance measurements. [Platform test dependencies](../../core-platform/build.gradle.kts) · [Smoke commands](../mvp/sprint2.md#scheduler-smoke-check)

## 2026-12-06 — Tie scheduler work to closeable plugin scopes

Each handle owns its registered listeners, delayed callbacks and outstanding worker jobs. A plugin can close one handle while its other scopes stay active. The Bukkit adapter closes every scope belonging to a disabling plugin and serializes scope closure with the posting of worker completions. Pending work is cancelled and running work receives interruption, so shutdown can finish without waiting for a worker. The configured capacity counts queued jobs behind one worker. Start with one worker to bound concurrent background activity and revisit that count when representative workloads show sustained saturation. [Scheduler contract](../../core-api/src/main/java/dev/pandadevx/core/api/TaskScope.java) · [Runtime design](../architecture/architecture.md#4-public-api-and-lifecycle)

## 2026-12-06 — Validate the on-disk settings before constructing the runtime

Install the bundled default file on first use, then load the on-disk YAML with Bukkit's throwing parser. Reading the raw value preserves the distinction between an integer and a quoted string. A malformed or incomplete file must surface to the operator before consumers can obtain a service. Keep the validated settings in the runtime for the lifetime of that enable cycle. [Configuration design](../architecture/architecture.md#9-configuration-and-diagnostics)

The initial queue capacity is 256 waiting tasks, with an inclusive range of 1–4096. The lower bound permits one pending task and the upper bound caps how many tasks can retain memory. Revisit these initial limits with scheduler workload measurements. [Default configuration](../../core-plugin/src/main/resources/config.yml)

## 2026-12-06 — Publish the facade last and track cleanup at acquisition

Bukkit service discovery is the first consumer contract. The facade starts as an interface so consumers can load it by type while lifecycle methods stay internal. Add service methods as their sprint items supply working implementations. [Runtime design](../architecture/architecture.md#4-public-api-and-lifecycle)

Each startup stage records its cleanup as it acquires resources. Recording only completed stages would leak resources if a stage failed partway. The runtime drains the same stack on rollback and disable, continuing past cleanup failures and preserving the original exception. The plugin records provider withdrawal before calling Bukkit registration because that call can notify listeners synchronously. [Lifecycle implementation](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/PandaCoreRuntime.java)

Read the supported PacketEvents version from the build's pin and require an exact match before startup. Revisit that check once the compatibility matrix covers another version. [Version catalog](../../gradle/libs.versions.toml)

## 2026-12-05 — Target Minecraft 1.21.11 for the first local alpha

**Status — verified for the Sprint 1 bootstrap.** Paper and Spigot both enabled and disabled PandaCore with PacketEvents and rejected it when PacketEvents was absent. [Smoke test results](verification.md#sprint-1-server-checks)

This target uses the Java 21 toolchain already available for local development and provides the real ItemDisplay needed for the later rendering baseline. Revisit the target when a consumer needs a newer Minecraft release or before deploying beyond the local alpha. [Paper Java requirements](https://docs.papermc.io/paper/getting-started/) · [1.21.11 ItemDisplay Javadoc](https://jd.papermc.io/paper/1.21.11/org/bukkit/entity/ItemDisplay.html)

| Component | Selection and evidence |
| --- | --- |
| Java and Gradle | JDK 21 for compilation and both servers. Local Java and javac reported 21.0.8. Pin the wrapper to Gradle 9.5.1. [Release](https://docs.gradle.org/9.5.1/release-notes.html) · [Java compatibility](https://docs.gradle.org/current/userguide/compatibility.html) |
| Paper | Minecraft 1.21.11, stable build 132. The published filename is `paper-1.21.11-132.jar`. [Build metadata and SHA-256](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/132) |
| Spigot | BuildTools revision `1.21.11`. The version manifest identifies Jenkins build 4598 and Spigot commit `56165cab196da9518bcb05be7183420eaf261410`. Record the actual server version from the smoke run. [Version manifest](https://hub.spigotmc.org/versions/1.21.11.json) · [Spigot release instructions](https://www.spigotmc.org/threads/spigot-bungeecord-1-21-11.715386/) |
| Shared compile API | Use `org.spigotmc:spigot-api` as `compileOnly`. The `1.21.11-R0.1-SNAPSHOT` repository lists JAR build `1.21.11-R0.1-20251231.154832-9`. Pin this timestamped snapshot during bootstrap. [Artifact metadata](https://hub.spigotmc.org/nexus/repository/snapshots/org/spigotmc/spigot-api/1.21.11-R0.1-SNAPSHOT/maven-metadata.xml) |
| PacketEvents | Use `com.github.retrooper:packetevents-spigot:2.14.0` as `compileOnly` where referenced. Install `packetevents-spigot-2.14.0.jar` on both servers. Its packaged `plugin.yml` reports `name: packetevents` and `version: 2.14.0`. [Development setup](https://docs.packetevents.com/introduction/development-setup/) · [Published Spigot/Paper artifact](https://modrinth.com/plugin/packetevents/version/m78nFxYg) |

Use a Bukkit `JavaPlugin` entry point and standard `plugin.yml` with `api-version: '1.21.11'` and `depend: [packetevents]`. The loader checks the hard dependency before PandaCore enables. Keep Sprint 1 limited to a clean enable and disable. Packet listener registration and virtual displays belong to M2. [Lifecycle Javadoc](https://jd.papermc.io/paper/1.21.11/org/bukkit/plugin/java/JavaPlugin.html) · [Descriptor reference](https://docs.papermc.io/paper/dev/plugin-yml/)
