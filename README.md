# PandaCore

> The lightweight foundation for immersive Minecraft server experiences.

PandaCore is the shared Java plugin framework behind **PandaDevX**. It provides reusable infrastructure for custom items, packet-based visuals, resource packs, textured inventories and persistence on modern Minecraft Java Edition servers — without requiring client-side mods.

**Status.** Sprint 2 development build `0.1.4` adds MiniMessage and item identity to the Bukkit service. The features below describe the full MVP scope.

## Features

| System | Purpose |
| --- | --- |
| Runtime | Service registration, lifecycle, configuration and managed scheduling |
| Packet engine | PacketEvents-backed protocol operations and diagnostics |
| Virtual entities | Client-side ItemDisplay rendering, viewer tracking and wearable attachments |
| Asset engine | Namespaced models, textures, font glyphs and resource pack compilation |
| Item engine | Custom item registry, model binding and persistent metadata |
| GUI engine | Textured inventory menus, buttons, editable slots and vanilla fallback |
| Storage | SQLite, asynchronous transactions, migrations and serialization |
| Diagnostics | Service health, resource tracking and optional integration contracts |

PandaCore is infrastructure only. Product-specific gameplay, storage ownership rules and commercial features belong in consumer plugins.

## Engineering principles

- Paper-first development with Spigot compatibility through platform adapters.
- Prefer Bukkit APIs for ordinary gameplay and PacketEvents for protocol-specific features.
- Prefer client-side rendering where practical; validate virtual passenger behavior against a real ItemDisplay baseline.
- Event-driven processing, dirty-state tracking and explicit resource ownership.
- No blocking database, network or pack compilation operations on the gameplay thread.
- Modular monolith with narrow public contracts, plain Java and constructor injection.
- Measure performance and compatibility before making release claims.

## Technology stack

| Technology | Role |
| --- | --- |
| Java | Implementation language |
| Gradle Kotlin DSL | Multi-module build and dependency management |
| Bukkit / Spigot and Paper | Server platform |
| PacketEvents | Required external packet library; ProtocolLib is not required |
| Adventure / MiniMessage | Text formatting |
| SQLite / JDBC | Local persistence |
| JUnit 5 | Automated testing |
| spark | Development profiling |

The same PandaCore `0.1.4` JAR passed text, item identity, startup and shutdown checks on Minecraft 1.21.11 with Paper 132 and Spigot 4598, using Java 21 and PacketEvents 2.14.0. [Verification record](docs/brain/verification.md#s24-text-and-item-identity-checks)

## Project structure

The five Gradle modules follow these boundaries.

```text
PandaCore/
├── README.md
├── AGENTS.md          # Start here for coding sessions
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/
│   └── libs.versions.toml
├── core-api/          # Public service contracts and DTOs
├── core-common/       # Internal pure Java helpers
├── core-platform/     # Bukkit and Paper platform adapters
├── core-runtime/      # Engines and orchestration
├── core-plugin/       # Plugin entry point and final packaging
└── docs/
    ├── architecture/  # Module boundaries and technical design
    ├── brain/         # Agent memory, scratchpad and verification
    ├── mvp/           # Product requirements and sprint plans
    └── rules/         # Development and verification rules
```

Base package: `dev.pandadevx.core`.

## Getting started

Install JDK 21 and run the following commands from the project root. The wrapper downloads Gradle 9.5.1 on first use. On Windows, list the modules and build them with:

```powershell
.\gradlew.bat projects
.\gradlew.bat clean build
```

On Linux or macOS:

```bash
sh ./gradlew clean build
```

The build produces two PandaCore artifacts and a separate test plugin.

| Build output | Use |
| --- | --- |
| `core-plugin/build/libs/PandaCore-0.1.4.jar` | Install on the server. It provides the service and requires enabled PacketEvents 2.14.0. |
| `core-api/build/libs/panda-core-api-0.1.4.jar` | Use on the consumer's compile classpath alongside the Bukkit API. |
| `test-consumer/build/libs/test-consumer-0.1.4.jar` | Install on a test server to exercise service discovery, scheduler teardown, text and item identity. Look for `Acquired the PandaCore service` in its enable log. |

Use the same plugin JAR on both Paper and Spigot. Each test server uses this layout.

```text
plugins/
├── packetevents-spigot-2.14.0.jar
└── PandaCore-0.1.4.jar
```

Resource packs require a configured reachable hosting URL; built-in hosting is not part of the MVP.

## Runtime configuration

On first startup, PandaCore writes this default to `plugins/PandaCore/config.yml`.

```yaml
worker:
  queue-capacity: 256
```

Set `worker.queue-capacity` to an unquoted integer from 1 to 4096. It limits how many tasks may wait behind the running worker. Restart the server to apply an edit. On success, the PandaCore logger reports the effective capacity. On failure, correct the file at the reported key or YAML location and restart.

## Developer API

Declare `depend: [PandaCore]` in the consumer's `plugin.yml`. Import `dev.pandadevx.core.api.PandaCore` and call `getServer().getServicesManager().load(PandaCore.class)` during enable. A null result means the service is unavailable. The server plugin supplies the API classes at runtime. [Test consumer](test-consumer/src/main/java/dev/pandadevx/core/testconsumer/PandaCoreTestConsumer.java)

Call `core.scheduler().openScope(this)` on the server thread to give tasks and listeners a lifetime tied to your plugin. Use `runLater` for a server-thread callback, `submit` for blocking I/O or pure computation with a server-thread completion, and `registerListener` with a dedicated Bukkit listener instance. A full worker queue rejects submissions immediately. Close a scope when its work ends. PandaCore also closes it when your plugin or PandaCore disables. [Scheduler contract](core-api/src/main/java/dev/pandadevx/core/api/TaskScope.java)

Use `core.text().send(player, "<gold>Hello, <name></gold>", Map.of("name", player.getName()))` on the server thread. Pass user values through the placeholder map so MiniMessage renders them literally. Use `NamespacedKeys.parse("example:tools/wand")` for an item type and `core.itemIdentity()` to store and retrieve it with an optional instance UUID. [Text and item identity smoke check](docs/mvp/sprint2.md#text-and-item-identity-smoke-check)

Planned services cover items, entities, assets, GUI and storage. Contracts remain provisional during the internal alpha.

## Development roadmap

| Milestone | Scope |
| --- | --- |
| M0 | Bootstrap, version matrix, Gradle and CI |
| M1 | Runtime, public API and shared helpers |
| M2 | Packet engine, virtual entities and attachments |
| M3 | Resource packs, assets and custom items |
| M4 | Textured GUI engine |
| M5 | Storage, integrations contract and diagnostics |
| M6 | Validation, benchmarks and internal alpha release |

Each milestone must build and pass its tests before proceeding. Real server and vanilla-client validation are required for packet rendering, resource packs and GUI behavior.

## Documentation

- Start a coding session with the [agent guide](AGENTS.md) and [agent memory](docs/brain/README.md).
- Find the next runtime task and its acceptance checks in [Sprint 2](docs/mvp/sprint2.md). See the completed bootstrap checks in [Sprint 1](docs/mvp/sprint1.md).
- Check product scope and release gates in the [MVP](docs/mvp/MVP.md).
- Look up module boundaries, lifecycle and threading in the [architecture](docs/architecture/architecture.md).
- Follow the [development rules](docs/rules/rules.md) and consult the [decision log](docs/brain/decisions.md) for choices made during implementation.

## License and distribution

PandaCore source and documentation are copyright © 2026 PandaDevX. All rights reserved. [Copyright notice](LICENSE)

---

**PandaDevX** — Mod-like experiences. Vanilla clients. Lightweight servers.
