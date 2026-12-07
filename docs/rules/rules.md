# Development rules

Use these rules when implementing or reviewing PandaCore changes. The [architecture](../architecture/architecture.md) defines the module dependencies and the [MVP](../mvp/MVP.md) defines the acceptance criteria.

## Development approach

1. Identify the observable outcome. Trace the entry point and its callers, then choose a check that would fail if the behavior were missing. For a bug, reproduce it when practical.
2. Find the module that owns the behavior. Read nearby code and tests, reuse existing contracts, and check any unfamiliar platform method against the pinned API version.
3. Make the smallest end-to-end change that meets the acceptance criteria. Use plain Java and pass dependencies through constructors. Apply the [Java design rules](#java-design) to make contracts, shared invariants and failure paths explicit.
4. Exercise the change through its normal entry point. Preserve behavior that existing callers rely on. If the change acquires resources or writes state, check what happens when it fails partway or runs again.

## Java design

- When implementing a rule, choose types that make its contract, valid inputs and failure paths clear at the call site. Prefer an interface at a service or adapter boundary so callers and tests can use the contract independently of its implementation.
- Use an enum for a closed set of states or choices. Prefer exhaustive switches when each case needs distinct behavior so a new enum value prompts a compiler check.
- Use an abstract class when related implementations share an invariant or lifecycle sequence. Keep the shared steps in the base class and expose only the hooks that vary. Use composition for behavior that can vary independently.
- Choose an established pattern for a specific source of complexity. For example, an adapter can isolate a platform dependency, and a strategy can give interchangeable policies their own focused tests. During review, trace a failing case through the chosen types and check that the caller can identify the rule that failed.

## Git and release workflow

Use `develop`, the default branch, to integrate day-to-day work. Start feature and fix branches from `develop` and open their pull requests back into `develop`. Use `main` for releases.

1. **`develop` → `version/<version>`**. When the release scope is ready, cut a branch such as `version/1.1.0`. Use it for the version bump, release notes, and fixes discovered during validation.
2. **`version/<version>` → `develop`**. After CI and the applicable smoke tests pass, merge the release preparation back through a pull request so fixes carry forward.
3. **`develop` → `main`**. Promote the reviewed release candidate through a pull request. Keep unrelated changes out of `develop` during this short promotion window. If its contents change, recheck the release scope and validate the resulting candidate before merging.
4. **Tag the release on `main`**. After CI passes on the release commit, tag it with the matching version, such as `v1.1.0`. Use the artifacts built from that commit when publishing.

## Versioning

Use `MAJOR.MINOR.PATCH` for PandaCore releases. The first MVP baseline is `1.0.0`. Sprint 2 incremented the patch for each implementation step, starting with `0.1.1` for S2.1 and `0.1.2` for S2.2. Sprint 3 follows the `0.2.x` development line from the M1 release, with `0.2.2` assigned to S3.2, `0.2.3` to S3.3 and `0.2.4` to S3.4.

| Part | When to increment | Example |
| --- | --- | --- |
| Patch (third) | Complete an implementation step within the current sprint line or ship a fix. | `0.1.1` → `0.1.2` |
| Minor (second) | Ship a completed sprint slice designated for a minor release. Reset patch to zero. | `1.0.1` → `1.1.0` |
| Major (first) | Ship a new MVP baseline or a change of comparable scope. Reset minor and patch to zero. | `1.4.2` → `2.0.0` for MVP 2 |

Set the version when preparing a release, or at the start of a development slice with an assigned version. At release, use the same number in the Gradle project version, the `version/<version>` branch, and the `v<version>` tag. Gradle carries the project version into the plugin descriptor and artifact filenames.

## Reuse and helper classes

- When two callers implement the same rule and a fix would need to reach both, give that rule one implementation. Search for an existing method first. Extract a private method for repetition within one class. For repetition across classes, put the operation on its natural owner or extract a focused helper class.
- Name helpers for the job they do. For example, an `ItemIdentityCodec` can own the keys and encoding used to read and write item identity. Item builders and item readers should both use it. Keep unrelated operations out of catch-all `Utils` classes.
- Keep a helper in its owning module. Move it to `core-common` when multiple modules need the same pure Java behavior. A helper that touches Bukkit item metadata belongs with the Bukkit-facing implementation. Pass dependencies explicitly and keep mutable state with its owner.
- Before combining similar code, compare each caller's inputs, failure behavior and lifecycle. Keep independently changing rules separate even when their current implementations look alike.

## Identity and lookup

| Subject | Rule |
| --- | --- |
| Players | Use the server-provided `Player#getUniqueId()` for player-owned records, session maps and persisted player references. Carry a typed `UUID` through Java. When a command accepts a name, resolve it at the command boundary and handle a failed lookup explicitly. Use names and display names for presentation. |
| Player sessions | Store the UUID for deferred work. Resolve the current player on the server thread when needed and handle disconnects. Before applying a delayed result, verify the original session is still active. A reconnect can create a new session for the same UUID. |
| Item types and instances | Use a namespaced key for the registered type. Assign an instance UUID only when the feature tracks an individual item, and preserve it across serialization. Read identity from persistent metadata so an anvil rename leaves it intact. |
| Inventory menus | Route events by the active inventory or its holder. A translated or duplicated title must still route to the correct session. |
| Virtual entities | Keep the logical attachment handle separate from the temporary protocol entity ID. Scope packet lookups to the viewer's tracked state and clear them on despawn. |

## Java imports and type names

- In production and test Java, use explicit, single-type imports and refer to types by their simple names. For example, import `java.util.UUID` once and write `UUID ownerId` in the class.
- Inline fully qualified class names (FQCNs) are prohibited in Java type references, including fields, signatures, annotations, constructor calls and static method calls. Use simple names directly for types in the same package or in `java.lang`. Remove unused imports and expand wildcard imports.
- If two types share a simple name, first check whether the conversion between them belongs in an existing adapter or whether a project-owned type needs a clearer name. Keep the import rule intact when resolving the collision.
- The rule applies to Java source. A loader field such as `main` in `plugin.yml` requires the fully qualified name of the plugin entry point.

## PandaCore implementation

- Put consumer-facing contracts in `core-api`, platform differences in `core-platform`, and service composition at the plugin entry point. Keep PacketEvents types behind the internal adapter.
- Whenever any implementation requires Minecraft version isolation (protocol/packet codecs, entity geometry, resource pack schemas, item model binding, or any future version-dependent API), define a version-agnostic interface in the owning package and put the concrete implementation under a versioned package path (`minecraft.v<major>_<minor>_<patch>`, e.g., `v1_21_11`), selected centrally through `MinecraftVersionAdapters`. Never scatter version checks or version-specific schemas in shared engine code so adding another Minecraft version only requires implementing the interfaces in a new `v<version>` package and registering it.
- Use common Bukkit APIs for shared behavior and isolate Paper-only calls. Keep Bukkit and PacketEvents provided by the server at runtime.
- Access Bukkit world and inventory state on the appropriate server thread. Move SQL, filesystem I/O and pack compilation to bounded workers. Check ownership before applying asynchronous results to a session.
- Give tasks, listeners and sessions an owner. Release acquired resources on partial startup failure and during shutdown.
- Keep product-specific gameplay in consumer plugins. Tie new public contracts to a concrete consumer need.

## State and failures

- Validate command arguments, configuration and serialized data where they enter the system. For malformed input, identify the offending field or key. For asynchronous failures, complete the operation with an error the caller can act on.
- Keep shared definitions immutable. Return a defensive copy when exposing mutable state, such as an `ItemStack` template. Capture only the values a worker needs before it leaves the server thread.
- Give persisted formats a schema version. When changing a format, exercise the reader or migration with data written by the previous version. Group related database writes in one transaction so a failure rolls them back together.

## Performance

- Review the cost of every implementation at its expected workload. Choose algorithms and data structures for how often the code runs and how much data it touches. Preserve correctness, thread safety and readability as you optimize.
- Keep tick, packet and event handlers proportional to the affected state. For example, when one attachment changes, update only its tracked viewers. Use lifecycle events for tracking, skip unchanged metadata and bound recurring work per tick. Avoid global player scans and per-entity repeating tasks.
- Look for repeated computation, temporary allocations and I/O in frequently executed paths. Cache a result when reuse justifies the memory cost. Define what invalidates it and when entries are released.
- When tuning a bottleneck, compare the same representative workload before and after the change. Measure the cost you intend to reduce, such as milliseconds per tick, allocations or packet deliveries. Report the workload, result and any material tradeoff alongside the functional checks.

## Verification

- Use the repository's Gradle wrapper once Sprint 1 supplies it. Run the smallest relevant check during development, then the full build before closing a build milestone. The [README](../../README.md) lists the build commands.
- Cover changes to pure logic with focused JUnit 5 tests where they catch a regression. Use a real server for plugin loading and lifecycle behavior, and a vanilla client for rendering, resource packs and inventory interactions.
- Record exact versions and observed results when claiming compatibility. For an unavailable check, record the missing prerequisite and the command or procedure needed to resume.
- Keep each change focused. Review the changed files for accidental edits, local server artifacts, credentials and generated output before handing off.
- Review changed Java files for inline FQCNs and wildcard imports, including in tests. A successful compilation alone cannot catch these style violations.
- Choose regression cases that distinguish the intended behavior. For player identity, exercise the same UUID with a changed display name and two different UUIDs with the same display name. For an extracted helper, check each affected caller, especially where callers handle missing or invalid data differently.
