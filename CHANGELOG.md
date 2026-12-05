# PandaCore changelog

## 0.1.0 — Sprint 1 bootstrap

- Established the five-module Java 21 build with Gradle 9.5.1 and GitHub Actions.
- Packaged the Bukkit plugin entry point and a separate API JAR. Public API contracts are scheduled for Sprint 2.
- Verified clean startup and shutdown on Minecraft 1.21.11 Paper build 132 and Spigot build 4598 with PacketEvents 2.14.0. Both loaders reported the missing dependency when PacketEvents was absent. [Smoke-test record](docs/brain/handoff.md#sprint-1-server-checks)
