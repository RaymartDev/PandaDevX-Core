# Build, Toolchain & CI Memory (M0)

Compact subsystem memory for Sprint 1 (`0.1.0`) and repository build guardrails. Read this when changing Gradle modules, dependencies, shading, Checkstyle, or CI.

## Pinned compatibility matrix

- **Toolchain**: Java 21 (21.0.8 locally), Gradle 9.5.1 wrapper (`.\gradlew.bat clean build` on Windows, `sh ./gradlew clean build` on Unix).
- **Minecraft / Servers**: Minecraft Java Edition 1.21.11 on Paper build 132 (`c5eb079`) and Spigot build 4598 (`4598-Spigot-56165ca-d74c5d8`).
- **Required external dependency**: `packetevents-spigot:2.14.0` (`depend: [packetevents]` in `plugin.yml`, exact version checked via bundled `packetevents.version`).
- **Compile APIs**: `org.spigotmc:spigot-api:1.21.11-R0.1-20251231.154832-9` (`compileOnly`); `core-platform` tests use MockBukkit `4.110.0` + Paper API + JUnit 6.

## Modules and packaging

- `core-api` → publishes `panda-core-api-<version>.jar` (`compileOnly` consumer contract; only depends on `spigot-api`).
- `core-common` → internal pure-Java helpers shared by multiple modules.
- `core-platform` → Bukkit/Paper adapters (`scheduler`, `text`, `itemIdentity`).
- `core-runtime` → engines, orchestration, PacketEvents adapter, versioned Minecraft adapters (`runtime.minecraft.v1_21_11`).
- `core-plugin` → composition root (`PandaCorePlugin`), builds shaded `PandaCore-<version>.jar` via Shadow plugin.
- `test-consumer` → dependent smoke-test plugin (`test-consumer-<version>.jar`).
- **Relocations** in [core-plugin/build.gradle.kts](../../core-plugin/build.gradle.kts): `net.kyori` → `dev.pandadevx.core.internal.kyori`, `com.google.gson` → `dev.pandadevx.core.internal.gson`. Bukkit and PacketEvents remain server-provided.

## Automated guardrails (`check` / CI)

- **Checkstyle** ([config/checkstyle/checkstyle.xml](../../config/checkstyle/checkstyle.xml)): enforced with `maxWarnings = 0` on both `main` and `test` sources across all Java modules. Prohibits wildcard imports, unused/redundant imports, and inline FQCNs.
- **API boundary check** (`:core-api:verifyApiBoundary` in [core-api/build.gradle.kts](../../core-api/build.gradle.kts)): scans compiled `core-api` `.class` files and fails if any reference to PacketEvents or `dev.pandadevx.core.runtime` is present.
- **CI** ([.github/workflows/build.yml](../../.github/workflows/build.yml)): caches Gradle dependencies; runs on PRs and pushes to `develop` and `main`.
