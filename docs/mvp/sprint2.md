# Sprint 2 — Build the M1 runtime

Deliver a Bukkit service that a dependent plugin can discover, use to schedule work, and release safely. The `0.1.2` build validates YAML settings before publishing the service. The `0.1.3` build adds owner-scoped scheduling and listeners. The `0.1.4` build adds shared text and item identity. [MVP requirements](MVP.md#3-functional-requirements) · [Runtime design](../architecture/architecture.md#4-public-api-and-lifecycle)

## Implementation order

- [x] **S2.1 — Publish the service through Bukkit.** Requires M0. Put the facade in `core-api`, lifecycle orchestration in `core-runtime`, and wiring in `core-plugin`. Check the enabled PacketEvents dependency against the supported version before acquiring resources. Publish the facade through Bukkit ServicesManager after successful initialization. Use a small dependent plugin throughout the sprint as the consumer.
  **Acceptance.** Compile the consumer against the API JAR and provided Bukkit API. Declare `depend: [PandaCore]` and retrieve the provider on enable. Test the unsupported dependency path and verify the error identifies the detected and supported versions. Inject a failure after acquisition and verify reverse-order cleanup, no published provider, and harmless repeated cleanup. Include a stage that acquires a resource and then fails before finishing.

- [x] **S2.2 — Validate runtime configuration and report startup failures.** Requires S2.1. Load typed YAML settings for the runtime, including bounded worker capacity. Validate before starting workers or publishing services. Give startup and shutdown messages a consistent plugin logger.
  **Acceptance.** Start with defaults, then with a valid override. Supply malformed YAML, a wrong field type, and an out-of-range capacity in separate runs. Each failure identifies the file and offending location or key, leaves the service unavailable, and allows a clean start after correction.

- [x] **S2.3 — Give scheduled work and listeners an owner.** Requires S2.2. Expose the scheduler through the facade. Support server-thread callbacks, bounded worker execution, and owner-scoped cancellation of tasks and Bukkit listeners. Reject new work during shutdown and discard late completions after an owner closes.
  **Acceptance.** Register two independent owners. Cancel one with a pending task, a listener and an in-flight worker. Fire an event and release the worker. Only the surviving owner's callbacks may apply changes. Verify thread affinity, visible queue rejection at capacity, and teardown with pending work. Repeat using an actual consumer disable and PandaCore shutdown.

- [x] **S2.4 — Exercise the shared text and metadata helpers.** Requires S2.3. Use a consumer message to exercise MiniMessage on Paper and Spigot. Add namespaced-key validation and focused Bukkit item/PersistentDataContainer (PDC) helpers for writing and reading identity. Keep platform-specific text delivery and mutable item handling in `core-platform`.
  **Acceptance.** Deliver a styled message on both servers and verify formatting and literal user input. Round-trip a namespaced type and an optional instance UUID through item metadata, rename the item, and read the same identity. Cover invalid keys, an ordinary item with no identity, and malformed stored metadata. Check that existing unrelated metadata survives the write. M3 owns the item registry, model binding and versioned item serialization.

- [x] **S2.5 — Verify the candidate on both servers.** Requires S2.1–S2.4. The [M1 verification record](../brain/verification.md#s25-m1-runtime-candidate) identifies the candidate commit and the results of the exit checks below.

## Scheduler smoke check

Install the test consumer and PandaCore on a disposable Paper or Spigot server with PacketEvents 2.14.0. Set `worker.queue-capacity` to `1` before startup. Run `pandacoresmoke owners` and then `pandacoresmoke consumer-disable` in the server console, waiting for the matching pass message each time. Stop and restart the server, then run `pandacoresmoke core-disable` and check its pass message before stopping. Both disable checks leave their target plugin disabled until restart.

## Text and item identity smoke check

Install the PandaCore and test consumer JARs from the same build with PacketEvents 2.14.0 on both test servers.

1. Run `pandacoresmoke identity` in the console. Wait for `Item identity smoke check passed`. The command checks a type and UUID round-trip, rename, type-only rewrite, preservation of lore and unrelated PDC data, and both absent and malformed identity.
2. In game, run `/pandacoresmoke text` with the test consumer's smoke permission. Verify that `PandaCore` appears bold and teal (`#34c9a5`) and that `<red>literal</red>` appears in gray with the angle brackets and tags visible.
3. Run `/pandacoresmoke text <bold>two words</bold>`. Verify that the supplied text and tags appear literally in gray without bold formatting. Stop the server cleanly after both checks.

## M1 exit checks

1. Run `sh ./gradlew clean build` on macOS or Linux or `.\gradlew.bat clean build` on Windows. Use Java 21 and confirm CI passes for the candidate. Inspect the plugin and API JARs. The consumer resolves its contracts from PandaCore, and the server supplies Bukkit and PacketEvents.
2. Record the plugin JAR's SHA-256. Use identical copies on Minecraft 1.21.11 Paper 132 (`c5eb079`) and Spigot `4598-Spigot-56165ca-d74c5d8`, with PacketEvents 2.14.0. Start the consumer, exercise the scheduler, listener, text and metadata checks, and stop cleanly. Verify service withdrawal, cancellation and absence of callbacks after teardown. Restart and repeat `pandacoresmoke owners`. Confirm the consumer logs that it acquired the service from its sole provider and that the scheduler smoke check passes its event delivery assertions.
3. On both servers, repeat startup with PacketEvents absent and with invalid configuration. Verify the loader or PandaCore identifies the cause, the consumer cannot acquire a service, and the server can stop cleanly. Exercise the incompatible dependency and partial-initialization paths from S2.1. Record which cases ran on a server and which used an injected failure.
4. Check off each item only after its acceptance checks pass. Record the commit, artifact checksum, Java and dependency versions, server builds and outcomes. For a pending check, name the prerequisite and procedure needed to finish it.

M1 covers CORE-01 and the shared CORE-02 helpers above. Packet transport and virtual entities begin in M2. Later milestones integrate the helpers into assets, items, menus and persistence.

## Release handoff

Sprint completion establishes M1 readiness. When preparing a release, cut `version/<version>` from `develop`, validate the versioned artifacts, and merge the version PR back into `develop`. Promote that candidate through a `develop` → `main` PR, then tag the release commit on `main` after CI passes. Reserve `1.0.0` for the first MVP baseline. [Release workflow](../rules/rules.md#git-and-release-workflow)
