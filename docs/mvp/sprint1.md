# Sprint 1 — Build and load PandaCore

Deliver the M0 bootstrap from the [MVP](MVP.md). A contributor should be able to build PandaCore from a clean checkout and load the resulting plugin alongside PacketEvents on the selected Paper and Spigot builds.

Work through the items in order. Runtime services and engine features begin in later milestones.

- [x] **S1.1 — Select one target matrix.** Selected the Java 21 / Minecraft 1.21.11 target and checked the PacketEvents release JAR. The [decision log](../brain/decisions.md) records the platform builds, dependencies, Gradle wrapper version and sources. Runtime verification is due in S1.5.
- [x] **S1.2 — Bootstrap Gradle.** The Gradle 9.5.1 wrapper lists all five [architecture modules](../architecture/architecture.md), and `clean build` succeeds. A temporary JUnit Jupiter test compiled and ran on Java 21. Dependency versions are in the [version catalog](../../gradle/libs.versions.toml).
- [x] **S1.3 — Package a loadable plugin.** Built the [plugin and separate API JAR](../../README.md#getting-started). Verified the entry point, expanded descriptor, hard PacketEvents dependency and absence of bundled server libraries. Temporary markers confirmed that the plugin packages all four internal module dependencies.
- [x] **S1.4 — Reproduce the build in CI.** GitHub Actions built commit `33db53e8839f28b3412233867837d14b9bf0f192` from a clean checkout on Ubuntu with Java 21 and Gradle 9.5.1. The successful run uploaded `pandacore-plugin` and `pandacore-api`. [Build PandaCore run #1](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47539677627)
- [x] **S1.5 — Smoke-test the same plugin JAR on both servers.** PandaCore 0.1.0 enabled and disabled cleanly on Paper and Spigot with PacketEvents 2.14.0. Both loaders identified missing `packetevents` and skipped PandaCore when the dependency was absent. [Server builds, outcomes and tested checksum](../brain/verification.md#sprint-1-server-checks)

Sprint 1 is complete. M1 begins with the public API and runtime lifecycle in the [MVP](MVP.md#4-implementation-milestones).
