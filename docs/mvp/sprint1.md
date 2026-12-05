# Sprint 1 — Build and load PandaCore

Deliver the M0 bootstrap from the [MVP](MVP.md). A contributor should be able to build PandaCore from a clean checkout and load the resulting plugin alongside PacketEvents on the selected Paper and Spigot builds.

Work through the items in order. Runtime services and engine features begin in later milestones.

- [x] **S1.1 — Select one target matrix.** Selected the Java 21 / Minecraft 1.21.11 target and checked the PacketEvents release JAR. The [decision log](../brain/decisions.md) records the platform builds, dependencies, Gradle wrapper version and sources. Runtime verification is due in S1.5.
- [x] **S1.2 — Bootstrap Gradle.** The Gradle 9.5.1 wrapper lists all five [architecture modules](../architecture/architecture.md), and `clean build` succeeds. A temporary JUnit Jupiter test compiled and ran on Java 21. Dependency versions are in the [version catalog](../../gradle/libs.versions.toml).
- [x] **S1.3 — Package a loadable plugin.** Built the [plugin and separate API JAR](../../README.md#getting-started). Verified the entry point, expanded descriptor, hard PacketEvents dependency and absence of bundled server libraries. Temporary markers confirmed that the plugin packages all four internal module dependencies.
- [ ] **S1.4 — Reproduce the build in CI.** Configure CI for the repository host to use the pinned Java toolchain and wrapper. Verify a clean checkout runs `clean build` and produces both artifacts. Record the successful run against the revision tested.
  The [GitHub Actions workflow](../../.github/workflows/build.yml) passed static validation, and a fresh local source copy produced both JARs with an empty Gradle cache. The hosted run and tested revision are pending a connected repository.
- [ ] **S1.5 — Smoke-test the same plugin JAR on both servers.** Start and stop each selected server with the pinned PacketEvents plugin installed. Confirm PandaCore enables and disables cleanly. Repeat startup without PacketEvents and verify that the loader identifies the missing dependency and PandaCore stays disabled. Record build identifiers and observed outcomes for each platform in the [handoff](../brain/handoff.md), then update the compatibility record in the decision log.

Close the sprint when all five checks pass. Hand off the artifact paths, CI run and smoke-test results before starting M1 runtime work.
