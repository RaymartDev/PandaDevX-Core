# Current handoff

Use this page to resume work. Replace stale entries when the state changes. Keep lasting rationale in the [decision log](decisions.md) and task completion in the [active sprint](../mvp/sprint2.md).

| Field | Current state |
| --- | --- |
| Sprint status | M0 complete. S2.1 service discovery and lifecycle rollback complete. The current build is `0.1.1`. |
| Build verified | Java 21.0.8, Gradle 9.5.1. The clean build produced the plugin, public API and dependent test plugin. [Build commands and artifacts](../../README.md#getting-started) |
| CI | S2.1 awaits a remote build. The last recorded CI check was [Sprint 1 build #1](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47539677627). |
| Next action | Start S2.2 at `0.1.2` for typed YAML configuration and startup failure reporting. [Sprint 2 acceptance checks](../mvp/sprint2.md) |

## S2.1 service checks

The corrected `PandaCore-0.1.1.jar` has SHA-256 `2d49c1ba58a953a8712a22e78c56c7da0c5f2932f2018918ceb680a92e3bab40`. Its clean build and all three lifecycle tests passed. The API JAR is byte-identical to the earlier build. An entry-by-entry comparison of the plugin and test consumer found only the version field in each `plugin.yml` changed.

The Minecraft 1.21.11 server checks below ran on implementation commit `d67e076` using the earlier `PandaCore-0.2.1.jar`, SHA-256 `d5dffa959e825f778520a0c01aea94ff4c884091426b2e05565f574bb8a29137`.

| Check | Observed result |
| --- | --- |
| Build and packaging | `.\gradlew.bat --offline clean build` passed. The consumer compiled against the API JAR and provided Spigot API. Its JAR contains its own entry point and descriptor. The PandaCore plugin supplies the facade at runtime. |
| Supported dependency | On Paper 132 (`c5eb079`) and Spigot `4598-Spigot-56165ca-d74c5d8` with PacketEvents 2.14.0, the consumer acquired the service during enable. Both servers reached `Done` and exited normally on `stop`. |
| Unsupported dependency | On both servers, an isolated copy of PacketEvents 2.14.0 with its descriptor changed to report `2.13.0` exercised the version check. PandaCore identified the detected and required versions and disabled itself. The consumer reported the service unavailable and disabled itself. Both servers reached `Done` and stopped. |
| Injected failures and shutdown | Three runtime tests passed. A stage failed after recording its own resource, rollback ran in reverse order and preserved both startup and cleanup errors. A failed publication withdrew the partially published provider. Normal shutdown withdrew the provider before other cleanup, and repeated cleanup was harmless. [JUnit cases](../../core-runtime/src/test/java/dev/pandadevx/core/runtime/PandaCoreRuntimeTest.java) |

## Sprint 1 server checks

Ran all four cases with Java 21.0.8 using byte-identical copies of `PandaCore-0.1.0.jar`. The SHA-256 was `d57bafb8c08fc29a4bd790e9bcf7bf238b58b694e423479d1a1216e81296e9d1`.

| Minecraft 1.21.11 server | With PacketEvents 2.14.0 | With PacketEvents absent |
| --- | --- | --- |
| Paper 132 (`c5eb079`) | Reached `Done`. PandaCore enabled on startup and disabled on `stop`. | Reported missing `packetevents` for PandaCore. The server reached `Done` and stopped cleanly. |
| Spigot `4598-Spigot-56165ca-d74c5d8` | Reached `Done`. PandaCore enabled on startup and disabled on `stop`. | Reported unknown dependency `packetevents` for PandaCore. The server reached `Done` and stopped cleanly. |

When handing off a partial task, identify the sprint item, files changed, checks run and their results. Leave one concrete next action, including any missing prerequisite. Keep machine-specific paths, credentials and raw server logs out of memory.
