# Current handoff

Use this page to resume work. Replace stale entries when the state changes. Keep lasting rationale in the [decision log](decisions.md) and task completion in the [active sprint](../mvp/sprint2.md).

| Field | Current state |
| --- | --- |
| Latest milestone | Sprint 1, M0 bootstrap, complete |
| Build verified | S1.3 complete. The Java 21 clean build produced the [plugin and API JARs](../../README.md#getting-started). The plugin contains its entry point and descriptor. The API JAR is reserved for M1 contracts. |
| CI verified | S1.4 complete. [Build PandaCore run #1](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47539677627) built commit `33db53e8839f28b3412233867837d14b9bf0f192` and uploaded both JARs. |
| Next action | Start S2.1 in the [Sprint 2 plan](../mvp/sprint2.md). Publish the first Bukkit service and verify lifecycle rollback with a dependent test plugin. |

## Sprint 1 server checks

Ran all four cases with Java 21.0.8 using byte-identical copies of `PandaCore-0.1.0.jar`. The SHA-256 was `d57bafb8c08fc29a4bd790e9bcf7bf238b58b694e423479d1a1216e81296e9d1`.

| Minecraft 1.21.11 server | With PacketEvents 2.14.0 | With PacketEvents absent |
| --- | --- | --- |
| Paper 132 (`c5eb079`) | Reached `Done`. PandaCore enabled on startup and disabled on `stop`. | Reported missing `packetevents` for PandaCore. The server reached `Done` and stopped cleanly. |
| Spigot `4598-Spigot-56165ca-d74c5d8` | Reached `Done`. PandaCore enabled on startup and disabled on `stop`. | Reported unknown dependency `packetevents` for PandaCore. The server reached `Done` and stopped cleanly. |

When handing off a partial task, identify the sprint item, files changed, checks run and their results. Leave one concrete next action, including any missing prerequisite. Keep machine-specific paths, credentials and raw server logs out of memory.
