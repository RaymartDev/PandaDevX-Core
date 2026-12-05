# Implementation decisions

Use this log when a choice will affect later work, such as the supported version matrix or the dependency packaging strategy. The initial design decisions and their rationale already live in the [architecture](../architecture/architecture.md).

For each new decision, add a dated heading naming the choice. Record what was selected, why, the evidence behind it, and what would justify revisiting it. Link to the affected specification, sprint item or build file. If a later decision replaces it, link the two entries so a future contributor can trace the change.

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
