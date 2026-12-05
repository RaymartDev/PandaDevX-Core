# Runtime verification

Use these records to check which artifact ran, what passed and how to repeat the checks. See the [current handoff](handoff.md) for the branch and next action.

## 0.2.0 release

The local `0.2.0` build passed all 18 tests with Java 21.0.8 and Gradle 9.5.1. The plugin JAR changed only the version in `plugin.yml` relative to the S2.5 candidate, and the API JAR was byte-identical to the `0.1.4` candidate API. The plugin and consumer descriptors both reported `0.2.0`.

Paper 132 and Spigot `4598-Spigot-56165ca-d74c5d8` used identical `PandaCore-0.2.0.jar` files with SHA-256 `ffbb182c236bd9e5b2a99dda5558a580954aec1edbd8273fd4e206fd1cd00587`, Minecraft 1.21.11 and PacketEvents 2.14.0. Both passed text, item metadata, sole-provider discovery on startup and restart, and scheduler teardown by owner closure, consumer disable, and PandaCore disable.

The verified release tree merged into `main` at `c261232ec3393d5f887b3c5c9ee6bdfe5b61ff83` through [PR #11](https://github.com/RaymartDev/PandaDevX-Core/pull/11). Its [main build](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47551359223) passed and uploaded plugin and API artifacts that matched the locally verified JARs byte for byte. [`v0.2.0`](https://github.com/RaymartDev/PandaDevX-Core/tree/v0.2.0) points to that commit.

## S2.5 M1 runtime candidate

Candidate `c094737a1c93488fccc5b4f80c9a8a4f9b8ac41a` built with Java 21.0.8 and Gradle 9.5.1. The offline clean build passed all 18 tests, including the three injected runtime lifecycle cases. The API JAR contained only API classes, the plugin JAR supplied the API at runtime, and the consumer contained no API copies. Bukkit and PacketEvents stayed server-provided. [Hosted candidate build](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47550123272)

Both Minecraft 1.21.11 servers used byte-identical `PandaCore-0.1.4.jar` files with SHA-256 `b581186bec70c55f1c5c5861f05d268996c97184cb49cbeb1c461bc7e834df19`. The matrix used Paper 132 (`c5eb079`), Spigot `4598-Spigot-56165ca-d74c5d8`, Java 21.0.8 and PacketEvents 2.14.0.

| Case | Result on both servers |
| --- | --- |
| Normal start and restart | The consumer resolved exactly one provider on each start. The owner check verified one delivery per listener per event, server-thread callbacks, capacity rejection and cancellation without late delivery. Actual consumer and PandaCore disable passed, including service withdrawal on PandaCore disable. |
| Text and item metadata | A headless client received bold teal text and literal gray placeholder values. The item check passed round-trip, rename, metadata preservation, and rejected invalid keys and malformed identity. |
| Invalid configuration | Malformed YAML reported the file and location. Wrong-type and out-of-range values reported the file and key. Each left the service unavailable and preserved the input file. |
| Absent and incompatible PacketEvents | The loaders identified the missing hard dependency. With a test copy of PacketEvents 2.14.0 whose descriptor reported `2.13.0`, PandaCore identified both the detected and required versions. The consumer could not obtain a provider in either case. |
| Recovery and stop | Restoring valid settings and the original PacketEvents JAR let the consumer acquire the service again. All eight starts on each server reached `Done` and exited normally on `stop`. |

The initial malformed-YAML run exposed a classloading error in the test consumer after PandaCore disabled itself. The candidate checks dependency enablement before resolving API classes. Both servers then reported the service unavailable without a consumer classloading error. [M1 exit checks](../mvp/sprint2.md#m1-exit-checks)

## S2.4 text and item identity checks

Built from the S2.4 working tree based on `4bbaf2f`. Both servers used byte-identical copies of `PandaCore-0.1.4.jar`, SHA-256 `b581186bec70c55f1c5c5861f05d268996c97184cb49cbeb1c461bc7e834df19`. The Minecraft 1.21.11 matrix used Paper 132 (`c5eb079`), Spigot `4598-Spigot-56165ca-d74c5d8`, Java 21.0.8 and PacketEvents 2.14.0.

The offline clean build passed with Gradle 9.5.1 and Java 21.0.8. It ran 5 MockBukkit scheduler tests, 10 YAML loader cases and 3 runtime lifecycle tests. The plugin, API and test consumer JARs passed packaging inspection. [Build commands and artifacts](../../README.md#getting-started)

| Check | Observed result on both servers |
| --- | --- |
| Text delivery | A headless Minecraft 1.21.11 client received system chat with a bold `PandaCore` prefix in `#34c9a5` and gray literal text for both `<red>literal</red>` and `<bold>two words</bold>`. |
| Item metadata | The consumer round-tripped a namespaced type and UUID, read the same identity after a display-name change, and cleared the UUID on a type-only rewrite. The write preserved the display name, lore and unrelated PDC data. |
| Validation | Ordinary and unrelated-only items yielded no identity. The consumer rejected invalid namespaced keys, a malformed UUID, a stored type with the wrong data type or key format, and an unsupported schema version. Errors identified the offending input or field. |
| Lifecycle | Each server reached `Done`, the test consumer acquired the service, and PandaCore logged runtime shutdown on `stop`. Both server processes exited normally. |

[Smoke commands](../mvp/sprint2.md#text-and-item-identity-smoke-check)

## MockBukkit scheduler regression tests

Run `.\gradlew.bat :core-platform:test` on Windows or `sh ./gradlew :core-platform:test` on macOS or Linux. The suite verifies exact tick delivery, isolation between scopes of the same plugin, stale scopes after consumer disable and re-enable, scheduler shutdown, and reuse of a cancelled job's queue slot while a worker is busy. [Scheduler tests](../../core-platform/src/test/java/dev/pandadevx/core/platform/BukkitSchedulerServiceTest.java)

## S2.3 scheduler checks

Implementation commit `d4aa35a`. Both servers used byte-identical copies of `PandaCore-0.1.3.jar`, SHA-256 `37fc49f8e6372f099189e120c5791d38a22353686bd8f5fc23b24e0c2ef5ca42`. The Minecraft 1.21.11 matrix used Paper 132 (`c5eb079`), Spigot `4598-Spigot-56165ca-d74c5d8`, Java 21.0.8 and PacketEvents 2.14.0.

| Check | Observed result on both servers |
| --- | --- |
| Explicit owner closure | Two owners registered listeners and scheduled work. Closing one scope twice removed its queued worker, listener and delayed callback. Its running worker received interruption and returned without delivering a completion. The other scope kept receiving callbacks, including the original failure from a worker. |
| Capacity and thread affinity | With one running worker and one queued job, another submission was rejected with the configured capacity. Closing the affected scope freed the queue slot. Background work ran off the server thread, while delayed callbacks, worker results and worker failures arrived on the server thread. |
| Consumer plugin disable | Bukkit disabled the consumer with work outstanding. Its scope rejected new work, discarded the late completion and stopped receiving events. The other owner's listener and callbacks still ran. |
| PandaCore disable | Bukkit disabled PandaCore with both scopes active. Neither scope delivered further events or callbacks, new work was rejected and Bukkit service discovery returned no provider. |

Both starts on each server reached `Done` and exited normally on `stop`. [Smoke commands](../mvp/sprint2.md#scheduler-smoke-check)

## S2.2 configuration checks

Implementation commit `901bc36`. Both servers used byte-identical copies of `PandaCore-0.1.2.jar`, SHA-256 `03fdc4bce0814c19cf3c310561b0ba5dd55f4cfc2555b4991a78fa4779ecbd61`. The test matrix used Minecraft 1.21.11, Paper 132 (`c5eb079`), Spigot `4598-Spigot-56165ca-d74c5d8`, Java 21.0.8 and PacketEvents 2.14.0.

Seven starts passed on each server. Every run reached `Done` and exited normally on `stop`. Every supplied configuration remained byte-for-byte intact.

| Configuration | Result on both servers |
| --- | --- |
| First startup | Created the default file, logged capacity 256 and published the service to the dependent plugin. |
| Unclosed YAML sequence, then 32 | Reported the filename, line and column. After correction, logged capacity 32 and the consumer acquired the service. |
| Quoted `'32'`, then 64 | Reported the file, key and required integer type. After correction, logged capacity 64 and the consumer acquired the service. |
| 4097, then 128 | Reported the file, key, offending value and allowed range. After correction, logged capacity 128 and the consumer acquired the service. |

In all six invalid starts, the dependent plugin reported the service unavailable. All eight successful starts logged runtime shutdown.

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
