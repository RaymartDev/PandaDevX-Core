# Current handoff

Use this page to resume work. Replace stale entries when the state changes. Keep lasting rationale in the [decision log](decisions.md) and task completion in the [active sprint](../mvp/sprint1.md).

| Field | Current state |
| --- | --- |
| Active work | Sprint 1, M0 bootstrap |
| Last verified | Both Minecraft 1.21.11 servers reached `Done` with PacketEvents 2.14.0 enabled. The startup logs identify Paper build 132 (`c5eb079`) and Spigot build `4598-Spigot-56165ca-d74c5d8`. The [decision log](decisions.md) holds the selected versions and sources. |
| Build verified | S1.3 complete. The Java 21 clean build produced the [plugin and API JARs](../../README.md#getting-started). The plugin contains its entry point and descriptor. The API JAR is reserved for M1 contracts. |
| CI verified | S1.4 complete. [Build PandaCore run #1](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47539677627) built commit `33db53e8839f28b3412233867837d14b9bf0f192` and uploaded both JARs. |
| Next action | S1.5. Smoke-test the same PandaCore JAR on Paper and Spigot with PacketEvents installed, then repeat startup with PacketEvents absent to check the hard dependency. |
| Awaiting verification | PandaCore startup, shutdown and missing-dependency checks on both servers. |

When handing off a partial task, identify the sprint item, files changed, checks run and their results. Leave one concrete next action, including any missing prerequisite. Keep machine-specific paths, credentials and raw server logs out of memory.
