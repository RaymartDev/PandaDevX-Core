# Runtime verification

Use these records to check which artifact ran, what passed and how to repeat the checks. See the [current handoff](handoff.md) for the branch and next action.

## S4.4 custom item registry, model binding and serialization (`0.3.4`)

On branch `feature/s4.4-custom-items` (based on `develop` at `3a13f7b`), `.\gradlew.bat clean build` passed with Java 21 and Gradle 9.5.1:
- All 130 JUnit tests passed (`core-api`: 19; `core-platform`: 13; `core-runtime`: 75, including `DefaultItemServiceTest` (8), `ItemDefinitionTest` (3), `ItemModelBindingTest` (2), `BukkitVirtualDisplayServiceMetadataTest` (3), `ItemDisplayMetadataTest` (5, exercising real PacketEvents 2.14.0 1.21.11 `ComponentTypes.ITEM_MODEL` encoding/decoding/replacement), and `MinecraftVersionAdaptersTest` (2); `core-plugin`: 23).
- Checkstyle (`checkstyleMain` and `checkstyleTest`) passed across all modules with 0 warnings.
- `:core-api:verifyApiBoundary` passed with zero PacketEvents or `core-runtime` references in `core-api`.
- Pending: real Paper 132 and Spigot 4598 + vanilla 1.21.11 client checks confirming a registered custom textured item (`testconsumer:traveler_backpack`) renders in inventory/hand and on a player's back via the S3.4 passenger attachment, preserves identity across anvil rename and serialization round-trip, and degrades cleanly to its vanilla base item when the pack is declined.

## S4.3 external pack delivery and per-player status tracking (`0.3.3`)

On branch `feature/s4.3-pack-delivery` (based on `develop` at `8c2cbdc`), `.\gradlew.bat clean build` passed with Java 21 and Gradle 9.5.1:
- All 111 JUnit tests passed (`core-api`: 19; `core-platform`: 13, including 8 new MockBukkit tests in `BukkitPackDeliveryServiceTest`; `core-runtime`: 56, including 11 in `DefaultAssetServiceTest`; `core-plugin`: 23 in `RuntimeConfigLoaderTest`).
- Checkstyle (`checkstyleMain` and `checkstyleTest`) passed across all modules with 0 warnings.
- `:core-api:verifyApiBoundary` passed with zero PacketEvents or `core-runtime` references in `core-api`.
- Pending: real Paper 132 and Spigot 4598 + vanilla 1.21.11 client smoke run against a local HTTP endpoint confirming pack load on accept and clean vanilla fallback on decline.

## S4.2 version-specific resource pack compiler (`0.3.2`)

On branch `feature/s4.2-pack-compiler` (based on `develop` at `9ad2c47`), `.\gradlew.bat clean build` passed with Java 21 and Gradle 9.5.1:
- All 89 JUnit tests passed (`core-api`: 19; `core-platform`: 5; `core-runtime`: 55, including `ResourcePackCompilerTest` (11), `PackBuildServiceTest` (4), `DefaultAssetServiceTest` (10), and `ResourcePackFormatTest` (2); `core-plugin`: 10).
- Checkstyle (`checkstyleMain` and `checkstyleTest`) passed across all modules with 0 warnings.
- `:core-api:verifyApiBoundary` passed with zero PacketEvents or `core-runtime` references in `core-api`.

## S4.1 asset registry and deterministic glyph allocation (`0.3.1`)

On branch `feature/s4.1-asset-registry` at commit `f1b3763` ([PR #18](https://github.com/RaymartDev/PandaDevX-Core/pull/18) into `develop`), `.\gradlew.bat clean build` passed with Java 21 and Gradle 9.5.1:
- All 71 JUnit tests passed (`core-api`: 19 in `AssetKeysTest`; `core-platform`: 5; `core-runtime`: 37, including `DefaultAssetServiceTest` (9), `DeterministicGlyphAllocatorTest` (3), and `JsonGlyphAllocationStoreTest` (4); `core-plugin`: 10).
- Checkstyle (`checkstyleMain` and `checkstyleTest`) passed across all modules with 0 warnings.
- `:core-api:verifyApiBoundary` passed with zero PacketEvents or `core-runtime` references in `core-api`.

## 0.3.0 release

M2 (`0.3.0`) merged into `develop` at `0002fe5` via [PR #16](https://github.com/RaymartDev/PandaDevX-Core/pull/16) and promoted to `main` at `8215e5aad98bc817293b476080779ea0c77df099` via [PR #17](https://github.com/RaymartDev/PandaDevX-Core/pull/17). GitHub Actions [main build 47581077505](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47581077505) passed all 36 tests, Checkstyle (including inline-FQCN enforcement), and `:core-api:verifyApiBoundary`. Tag [`v0.3.0`](https://github.com/RaymartDev/PandaDevX-Core/tree/v0.3.0) points to `8215e5a`.

## S3.4 passenger selection, interpolation & wearer visibility

On branch `fix/s3.4-passenger-attachments` (based on `origin/develop` at `8fd2101`), `.\gradlew.bat clean build` passed with Java 21 and Gradle 9.5.1:
- All 36 JUnit tests passed (`core-platform`: 5, `core-plugin`: 10, `core-runtime`: 21, including new `AttachmentFrameTest`, `WearerVisibilityPolicyTest`, and `ItemDisplayMetadataTest`).
- Checkstyle (`checkstyleMain` and `checkstyleTest`) passed across all modules with 0 warnings.
- `:core-api:verifyApiBoundary` passed with zero PacketEvents or `core-runtime` references in `core-api`.
- Pending: real Paper 132 and Spigot 4598 in-game visual check of walk, sprint, fall, Elytra glide, and wearer visibility (`hidden` / `pitch` / `always`) with vanilla 1.21.11 client before merging into `develop` and cutting `version/0.3.0`.

## S3.4 attachment renderer

The pre-refactor `0.2.4` prototype was based on the S3.3 merge at `d922182`. Java 21.0.8 and Gradle 9.5.1 passed `./gradlew.bat --offline clean build`, including 21 tests. The following artifacts were used for the visual comparison.

| Artifact | SHA-256 |
| --- | --- |
| `PandaCore-0.2.4.jar` | `fc6c443f147a9ac04b3e4a1e88a039fd8f303710ec2c098813903d39cfc92a1f` |
| `test-consumer-0.2.4.jar` | `41c600eca1f53a941fa8daa0aa673847ddd5e62494de383baa221ddfab4b29c6` |

Both fixtures used the candidate JARs with PacketEvents 2.14.0 and vanilla Minecraft Java 1.21.11. The coexistence fixture used ProtocolLib `5.5.0-SNAPSHOT`, [Jenkins build 776](https://ci.dmulloy2.net/job/ProtocolLib/776/) at `e9b3db1`, with SHA-256 `48ac50136b435f5af665766806449f535b19b52d4554539a1a74061ee5a422bf`.

| Server | Packet observations | Vanilla screenshots |
| --- | --- | --- |
| Paper `1.21.11-132`, `c5eb079` | Spawn, initial axe and transform, then mount. Verified the real passenger before attachment, dismount and remount while attached, eligibility transfer, range, world transfer, viewer respawn and reconnect. Consumer disable restored the real passenger list and destroyed the display. The world ItemDisplay count stayed at zero. Standing and sneaking generated transform updates, and one settled idle sample produced no repeat metadata. | [Back](evidence/s34/paper-passenger-back.png) · [Head](evidence/s34/paper-passenger-head.png) · [Sneaking](evidence/s34/paper-passenger-back-sneaking.png) · [With an armor stand passenger](evidence/s34/paper-passenger-back-with-real-passenger.png) · [After hiding](evidence/s34/paper-passenger-back-hidden.png) · [Range return](evidence/s34/paper-passenger-back-range-return.png) · [Real reference](evidence/s34/paper-reference-back.png) |
| Spigot `4598-Spigot-56165ca-d74c5d8` | The protocol fixture with ProtocolLib verified packet order, the initial real passenger, dismount and remount while attached, selective visibility, sneaking and range exit. After its teleport back the scripted client was physically close, but Bukkit had yet to mark it tracked even after the assertion timed out. A vanilla viewer retracked and saw one back display after the same excursion. | [Back](evidence/s34/spigot-passenger-back.png) · [Head](evidence/s34/spigot-passenger-head.png) · [With an armor stand passenger](evidence/s34/spigot-passenger-back-with-real-passenger.png) · [After hiding](evidence/s34/spigot-passenger-head-hidden.png) · [Range return](evidence/s34/spigot-passenger-back-range-return.png) · [Real reference](evidence/s34/spigot-reference-head.png) |

ProtocolLib's mount-packet observer ran on both servers. Two vanilla viewers confirmed the eligibility swap and range exit and return on each platform. The armor stand remained mounted in both views and on the server. On Spigot the eligible viewer also saw one axe after a world transfer. [Paper Viewer A eligible](evidence/s34/paper-protocollib-viewer-a-visible.png) · [Paper Viewer A ineligible](evidence/s34/paper-protocollib-viewer-a-hidden.png) · [Paper Viewer B eligible](evidence/s34/paper-protocollib-viewer-b-visible.png) · [Paper Viewer B ineligible](evidence/s34/paper-protocollib-viewer-b-hidden.png) · [Paper range return](evidence/s34/paper-protocollib-range-return.png) · [Spigot Viewer A eligible](evidence/s34/spigot-protocollib-viewer-a-visible.png) · [Spigot Viewer A ineligible](evidence/s34/spigot-protocollib-viewer-a-hidden.png) · [Spigot Viewer B eligible](evidence/s34/spigot-protocollib-viewer-b-after-swap.png) · [Spigot Viewer B ineligible](evidence/s34/spigot-protocollib-viewer-b-hidden.png) · [Spigot range return](evidence/s34/spigot-protocollib-range-return.png) · [Spigot world return](evidence/s34/spigot-protocollib-world-return.png)

The movement renderer sent the expected initial position and one-tick interpolation setting for the Paper head anchor and delivered a position update on subject movement. The Paper movement back capture shows the subject's nameplate. The passenger path sometimes hid that nameplate until the item was detached. In the Paper wearer check, the head axe entered first-person view at 75 degrees up. Neither sampled direction exposed the back axe in first person, and both anchors appeared in rear third person. [Movement back](evidence/s34/paper-movement-back.png) · [Head in first person](evidence/s34/paper-passenger-head-wearer-looking-up.png) · [Back in third person](evidence/s34/paper-passenger-back-wearer-third-person.png) · [Head in third person](evidence/s34/paper-passenger-head-wearer-third-person.png)

Each server processed a burst of 260 eligible pairs in two ticks. The server-thread metadata submission counts over six ticks were `[256, 4, 0, 0, 0, 0]`, and the protocol viewer received one spawn, metadata packet and destroy for each ID. Replay with `python .gradle/s34-smoke/run.py burst Paper` or `burst Spigot`.

Disabling PandaCore with an active passenger attachment on each server sent the restored real passenger list before destroying the display. The armor stand remained mounted on the server and the runtime logged its shutdown. Replay with `python .gradle/s34-smoke/run.py teardown Paper` or `teardown Spigot`.

The first two-viewer Paper capture lost Viewer A to `EXCEPTION_ACCESS_VIOLATION` in `glfw.dll` after the window helper reported `failed to activate captured window`. On the successful two-viewer runs, switch with Alt+Tab and use Minecraft's native F2 screenshots. The scripted swim and glide attempts did not capture a sustained pose. Verify those poses and the recovery to standing with a vanilla subject.

Replay using `python .gradle/s34-smoke/run.py coexistence Paper` or `coexistence Spigot`. The vanilla fixture is available with `visual-coexistence` and a server name. Compare both anchors during sprinting, swimming and gliding with a vanilla subject. Complete the remaining wearer, session and comparative workload checks under the [S3.4 playtest](../mvp/sprint3.md#server-and-vanilla-client-exit-checks). Renderer selection remains open.

### S3.4 version adapter regression

The `b747985` build passed `./gradlew.bat --offline clean build` with all 24 tests and passed the GitHub pull request build. The selector tests cover unsupported servers and mismatched client and server versions. A standalone transport can be constructed before PacketEvents starts and selects its adapters when it starts. This preserves the startup order exercised by the older S3.2 probe. [Draft PR #15](https://github.com/RaymartDev/PandaDevX-Core/pull/15) · [GitHub Actions run](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47566900735)

| Artifact | SHA-256 |
| --- | --- |
| `PandaCore-0.2.4.jar` | `855337fc3e4d9900ef73d0e4aa15448ba8ef0e84dc5c5702f100fe65f887edbb` |
| `test-consumer-0.2.4.jar` | `41c600eca1f53a941fa8daa0aa673847ddd5e62494de383baa221ddfab4b29c6` |

The original S3.2 probe passed metadata delivery, replacement, cancellation and owner isolation against these artifacts on Paper 132 and Spigot 4598. Each replay recorded four submissions, four observations, one replacement and one cancellation, with the expected owner callbacks. With ProtocolLib observing mounts, Paper passed the attachment coexistence and session replay, and Spigot restored the real passenger list before destroying the display on PandaCore shutdown. Use `python .gradle/s34-smoke/run.py metadata Paper` or `metadata Spigot` to repeat the metadata regression. The API and test-consumer JARs were checked with `jdeps`, and the plugin JAR contains the versioned implementations while the server provides Bukkit and PacketEvents.

### Integrated Sprint 3 verification

PR #15 merged at `8fd21011f9a91ac0e21a42711ed7eb82661a2aff`. Its source tree is identical to `b747985`. On Java 21.0.8 and Gradle 9.5.1, `./gradlew.bat --offline clean build` passed 24 tests and rebuilt both JARs with the SHA-256 values above. The pinned Paper 132 and Spigot 4598 fixtures ran those JARs with PacketEvents 2.14.0. [Develop CI run](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47567080415)

| Check | Paper 132 | Spigot 4598 |
| --- | --- | --- |
| PacketEvents metadata | Delivery, replacement, cancellation and owner isolation passed. | Same cases passed. |
| PandaCore disable with ProtocolLib | The real passenger stayed mounted. The rendered attachment detached and was destroyed. | Same cases passed. |
| 260-pair burst | Submitted 256 updates in one tick and four in the next, followed by four idle ticks. Each display produced one spawn, metadata and destroy packet. | Same cases passed. |
| Protocol coexistence and session replay | Passed spawn order, both anchors, passenger-list changes, sneak and stand, eligibility transfer, range return, viewer world change, respawn, reconnect and consumer disable. | Same cases passed on the retry at 72 blocks. At 96 blocks the scripted viewer untracked and failed to return to Bukkit's tracking set. At 56 blocks the mounted subject stayed tracked. |
| Three vanilla players | The subject and both observers joined. Window activation returned `failed to activate captured window`, and Viewer A crashed in `glfw.dll` while capturing the initial passenger back view. The subject and Viewer B remained connected. | Still pending with this build. |

`jdeps` found no runtime or PacketEvents references in the API and smoke consumer. `jar tf` confirmed the presence of both Minecraft 1.21.11 adapters and the absence of bundled Bukkit and PacketEvents classes from the plugin JAR.

The S3.3 regression probe also passed on both servers with the same artifacts. It covered an occupied ID, duplicate eligibility, a delayed update from the old connection, unrelated owner cleanup and repeat scope closure. The Paper run retried with the 250-block excursion from the S3.4 fixture after the shorter 56-block move produced no destroy. The Spigot probe without a real passenger passed at 56 blocks. Replay with `python .gradle/s33-smoke/run.py protocol Paper Spigot`.

In a manual Paper glide with the passenger back renderer active and the wearer eligible, the axe appears edge-on with a visible gap above the model in the external view. A wearer capture shows part of the axe at the top of the first-person view. Replay from the same platform with the movement renderer and compare the gap, orientation and return to standing. [Glide view](evidence/s34/paper-passenger-back-glide-user.png) · [Wearer first person](evidence/s34/paper-passenger-back-glide-first-person-user.png)

With the movement back renderer active, two grounded rear views show the axe toward opposite shoulders. A first-person capture taken in Creative shows axe pixels at the right edge. A separate image after the wearer returned to Survival shows the Elytra wings open and the axe edge-on with a visible gap above the back. Both virtual renderers showed separation in their glide frames. Compare the reference display under the same conditions and observe whether each attachment settles after landing. [Grounded right](evidence/s34/paper-movement-back-ground-right-user.png) · [Grounded left](evidence/s34/paper-movement-back-ground-left-user.png) · [Wearer first person](evidence/s34/paper-movement-back-first-person-user.png) · [Movement glide](evidence/s34/paper-movement-back-glide-user.png)

The real back reference also shows a visible gap above the model during Elytra flight on Paper. Landing recovery remains to be observed. [Real reference glide](evidence/s34/paper-real-back-glide-user.png)

Resume the visual comparison with `python .gradle/s34-smoke/m2-visual.py Paper` or `Spigot`. Use manual window switching and the in-game F2 capture. Compare both anchors with the three renderers during sprint acceleration, sustained swimming and gliding, then check standing recovery, the wearer's perspectives and both sides of the tracking transitions. Renderer selection and the `0.3.0` candidate acceptance remain open.

#### Scripted server workload

Run `python .gradle/s34-smoke/m2-benchmark.py Paper Spigot` to repeat the server workload. Each renderer uses one back attachment, the same scripted subject and both scripted viewers in the same scene. After six seconds of settling, sample ten seconds standing and ten seconds of 20 position submissions per second along the same straight path with repeated turns. The baseline uses the same input with no display. The Paper visual fixture remained open in the background during these samples.

| Server and renderer | Avg. MSPT standing / moving | CPU seconds standing / moving | Working set MiB standing / moving | Display packets per viewer standing / moving |
| --- | --- | --- | --- | --- |
| Paper baseline | 1.6 / 1.4 | 6.69 / 5.88 | 969→957 / 957→839 | 0 / 0 |
| Paper real | 1.7 / 1.7 | 5.22 / 5.38 | 493→462 / 465→502 | 4 position / 183 position |
| Paper passenger | 1.6 / 1.4 | 4.91 / 5.61 | 557→548 / 550→532 | 0 / 4 metadata |
| Paper movement | 1.0 / 1.2 | 4.06 / 4.94 | 399→413 / 413→418 | 0 / 163 position, 4 metadata |
| Spigot baseline | 5.6 / 2.0 | 1.58 / 2.61 | 642→673 / 674→657 | 0 / 0 |
| Spigot real | 2.7 / 2.0 | 0.72 / 1.33 | 587→512 / 512→297 | 4 position / 177 position |
| Spigot passenger | 2.4 / 2.2 | 0.81 / 0.84 | 375→399 / 401→383 | 0 / 4 metadata |
| Spigot movement | 2.7 / 2.1 | 0.84 / 1.34 | 388→350 / 252→188 | 0 / 176 position, 4 metadata |

`tick query` reports the recent 100-tick average. CPU and working set come from the server process at the phase boundaries. The samples show the traffic pattern, with one run per mode and JVM warmup or memory changes visible in the process measurements. Capture client FPS with vanilla clients under matched conditions before accepting the workload comparison. The virtual renderers use one task, which reconciles explicit viewer and attachment pairs and shares tracker snapshots and frames within the tick.

## S3.5 v0.3.0 draft candidate

`99e35c19629a7f578d714e6906b711277e9d5bc6` updates the release version and changelog. On Java 21.0.8 and Gradle 9.5.1, `./gradlew.bat --offline clean build` passed all 24 tests. Complete renderer acceptance and verify the release JARs on both pinned servers before merging. [Draft PR #16](https://github.com/RaymartDev/PandaDevX-Core/pull/16)

| Artifact | SHA-256 |
| --- | --- |
| `PandaCore-0.3.0.jar` | `d71dcb12cb2af03c8cb18e91d441bd963fadf6b6f43992c850b8c6ec53a68f16` |
| `test-consumer-0.3.0.jar` | `9647326a303bb93745f4f4e4e1e6a6a431d93db569427934b053062ac9bb5ff5` |

## S3.3 per-viewer displays

The `0.2.3` candidate source is `9946bcc` on `feature/s3.3-virtual-display-tracking`, based on the S3.2 merge at `007f686`. Java 21.0.8 and Gradle 9.5.1 passed `./gradlew.bat --offline clean build :test-consumer:dependencies --configuration compileClasspath`, including 20 tests. `jar tf` and `jdeps` confirmed that the consumer depends on the API and Bukkit without references to the runtime or PacketEvents. PandaCore leaves Bukkit and PacketEvents provided by the server.

| Artifact | SHA-256 |
| --- | --- |
| `PandaCore-0.2.3.jar` | `48cae04d629863889665d95d11ab740c3513eef1a8c7094cf4ff53a2ecdc421f` |
| `test-consumer-0.2.3.jar` | `9bfd783966be9b6f13195b2d4adca4624d6b7282612c95d6abe40fe29d8d7462` |

Both servers ran the same candidate JARs with PacketEvents 2.14.0. The protocol fixtures received one spawn followed by golden-axe metadata at half scale per eligible entry. Ineligible viewers received no spawn. The exit and return received a destroy and a fresh ID. Subject movement generated a teleport for the existing virtual entity. World transfer and respawn replaced the spawn, and reconnect sent fresh IDs and current appearance updates only to the new connection. Real ItemDisplay counts stayed at zero. The allocator rejected an injected live armor stand ID, leaving the stand intact. Duplicate grants produced one display. Disabling the smoke consumer destroyed its display while a separate probe owner remained usable. Closing the probe scope twice produced one destroy.

| Server | Packet replay |
| --- | --- |
| Paper `1.21.11-132`, `c5eb079` | Passed range, movement, world transfer, respawn, reconnect, collision and owner cleanup. |
| Spigot `4598-Spigot-56165ca-d74c5d8` | Passed the same cases. The range replay used a 56-block excursion outside the native 48-block player tracking range, with time for each tracking transition to settle. |

With two actual vanilla Java 1.21.11 clients connected to each server, the PacketEvents probe confirmed one spawn and metadata pair for the first viewer, destroy on eligibility loss, a separate spawn for the second viewer, destroy on range exit, and another fresh spawn with metadata on return. Both real ItemDisplay counts remained at zero. Both clients stayed connected through the check. The final traces are in `.gradle/s33-smoke/visual/Paper/server.log` and `.gradle/s33-smoke/visual/Spigot/server.log`.

Direct visual confirmation carries forward to S3.4. The window tool reported `failed to activate captured window`, and the targeted vanilla client crashed in `glfw.dll` on the capture attempts. During S3.4, use the [two-viewer playtest](../mvp/sprint3.md#s33-selective-display-playtest) to verify what each client renders on both pinned servers. Replay the protocol cases with `python .gradle/s33-smoke/run.py protocol Paper` or `python .gradle/s33-smoke/run.py protocol Spigot`.

## S3.2 internal PacketEvents adapter

The S3.2 working tree was based on `origin/develop` at `4dc2f82`, and the tested source was committed as `bfdc17f`. The focused runtime and packaging checks and `./gradlew.bat --offline clean build :test-consumer:dependencies --configuration compileClasspath` passed with Java 21.0.8 and Gradle 9.5.1. All 18 tests passed. Both Minecraft 1.21.11 fixtures used byte-identical `PandaCore-0.2.0.jar` files with SHA-256 `6de8daa877e697acf20a528ee5ef86c88a12f3990d26627a52df39049b03f8b7` and `test-consumer-0.2.0.jar` files with SHA-256 `2095ccb3b34b06bca500fc03f934193564e23320f4a3b7b9f274ff8c71907d8d`. [PR #13](https://github.com/RaymartDev/PandaDevX-Core/pull/13)

Paper 132 (`c5eb079`) and Spigot `4598-Spigot-56165ca-d74c5d8` ran with PacketEvents 2.14.0. A vanilla Java Edition 1.21.11 client watched the S3.1 head display over a scripted standing subject. A local probe plugin exercised the packaged runtime adapter and used Bukkit only on the server thread to capture the target and read the reference. The four scripted callbacks in each settled run executed on the packet thread. The server-side display remained a golden axe at half scale through all client updates.

| Step | Vanilla result on both servers | Submitted | Observed | Modified | Cancelled | Owner A / B |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Reference | Golden axe at scale `0.5` | 0 | 0 | 0 | 0 | 0 / 0 |
| Deliver | Diamond sword at scale `1.2` | 1 | 1 | 0 | 0 | 1 / 1 |
| Modify | The requested iron pickaxe became an emerald at scale `1.4` | 2 | 2 | 1 | 0 | 2 / 2 |
| Cancel | The emerald stayed visible and the redstone block never appeared | 3 | 3 | 1 | 1 | 3 / 3 |
| Close owner A twice | The requested iron pickaxe appeared at scale `0.8`, and only owner B saw the update | 4 | 4 | 1 | 1 | 3 / 4 |
| Unrelated traffic | A separate display changed from amethyst to lapis, and the chat message arrived | 4 | 4 | 1 | 1 | 3 / 4 |

| Server | Reference | Delivery | Modification | Cancellation | Isolation | Unrelated traffic |
| --- | --- | --- | --- | --- | --- | --- |
| Paper | [Axe](evidence/s32/paper-reference.png) | [Sword](evidence/s32/paper-delivered.png) | [Emerald](evidence/s32/paper-modified.png) | [Emerald retained](evidence/s32/paper-cancelled.png) | [Pickaxe](evidence/s32/paper-isolated.png) | [Lapis and chat](evidence/s32/paper-unrelated.png) |
| Spigot | [Axe](evidence/s32/spigot-reference.png) | [Sword](evidence/s32/spigot-delivered.png) | [Emerald](evidence/s32/spigot-modified.png) | [Emerald retained](evidence/s32/spigot-cancelled.png) | [Pickaxe](evidence/s32/spigot-isolated.png) | [Lapis and chat](evidence/s32/spigot-unrelated.png) |

On both servers the probe injected a failure from a `PandaCoreRuntime` startup stage after registering an adapter listener in PacketEvents. The listener list gained one entry and then returned from four to the original three identities. The startup exception propagated, the rolled-back callback never ran, and the existing owner continued receiving updates. Both test servers shut down normally. The first Spigot visual run also observed the real display's initial metadata, so the settled counter replay armed the listener after that packet and sampled each phase after processing.

`jar tf` and `jdeps --ignore-missing-deps -verbose:class` verified that the API JAR contains only the public API classes and the test consumer carries neither a PandaCore API copy nor references to PacketEvents or `core-runtime`. The consumer compile classpath contains the API and Spigot with its dependencies. The PandaCore JAR contains the internal adapter and leaves Bukkit and PacketEvents to the server. All S3.2 prerequisites were available. The local fixture used the existing [playtest launcher](../../runbook/s31-display-playtest.md) with `.gradle/s32-smoke/run.py`, `S32Probe.java` and `verify-counters.py` for the isolated server and counter replay.

### 0.2.2 development build

The offline clean build at `4eeada4` passed all 18 tests. The server plugin and test consumer JARs differed from their server-tested `0.2.0` counterparts only in the `version` fields in `plugin.yml`. The API JAR was byte-identical. The server plugin SHA-256 is `5ccf0bce76a02bc19bd2a2603921fe9a89176aa0acbfc637163f1eb159b4c0a9` and the test consumer SHA-256 is `4023aaa2a0d4b478abc15bea56352f1336d4d5112978e2935db3e2a5a833541b`.

Both hosted checks at `db94a84` initially hit Maven Central HTTP 429 during Gradle buildscript dependency resolution. The pull request retry passed at that commit. Both checks then passed on the first attempt at the `0.2.2` version commit `4eeada4` and uploaded the plugin and API artifacts. [Push build](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47558994836) · [Pull request build](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47559001273)

## S3.1 real ItemDisplay baseline

The tested working tree was committed as `46c5d58` and merged into `develop` at `4dc2f82`. The offline clean build (`.\gradlew.bat --offline clean build`) passed 18 tests with Java 21.0.8 and Gradle 9.5.1. Both Minecraft 1.21.11 servers used byte-identical copies of `PandaCore-0.2.0.jar` (SHA-256 `d94e2ba53cf2c77a4e623b9cb93d1695ced3fc780e9e56dfe5dbce143ffe416f`) and `test-consumer-0.2.0.jar` (SHA-256 `2095ccb3b34b06bca500fc03f934193564e23320f4a3b7b9f274ff8c71907d8d`) with PacketEvents 2.14.0. [PR #12](https://github.com/RaymartDev/PandaDevX-Core/pull/12)

A vanilla Java Edition 1.21.11 viewer observed a standing subject, a stationary 90-degree turn and a 2.7-block walk on Paper 132 (`c5eb079`) and Spigot `4598-Spigot-56165ca-d74c5d8`. A scripted 1.21.11 client drove the subject. The head display remained centered above the head. During a stationary turn, the axe on the back moved toward the shoulder while the rendered torso lagged behind the subject's yaw. It was behind the torso again after walking. The follow-up renderer comparison should replay this stationary turn.

| Server | Back | Head | Consumer disabled |
| --- | --- | --- | --- |
| Paper | [Standing](evidence/s31/paper-back-standing.png), [turned](evidence/s31/paper-back-turned.png), [moved](evidence/s31/paper-back-moved.png) | [Standing](evidence/s31/paper-head-standing.png), [turned](evidence/s31/paper-head-turned.png), [moved](evidence/s31/paper-head-moved.png) | [Display gone](evidence/s31/paper-after-disable.png) |
| Spigot | [Standing](evidence/s31/spigot-back-standing.png), [turned](evidence/s31/spigot-back-turned.png), [moved](evidence/s31/spigot-back-moved.png) | [Standing](evidence/s31/spigot-head-standing.png), [turned](evidence/s31/spigot-head-turned.png), [moved](evidence/s31/spigot-head-moved.png) | [Display gone](evidence/s31/spigot-after-disable.png) |

On each server, the loaded `ItemDisplay` count was zero before creation, one while active and zero after each removal. Repeating removal kept the count at zero. Disabling the consumer while the head display was active removed it from the viewer and the vanilla entity selector matched zero item displays. Both servers stopped normally. Separate console checks verified the default golden axe and half scale, exact position and rotation at both anchors, a stable display UUID during the turn and walk, and a count of one when switching anchors. [Reference procedure and transforms](../mvp/sprint3.md#s31-real-display-reference)

### Back-anchor centering and sprint follow-up

A solo playtester reported that the axe could look attached to either shoulder and could appear farther away while sprinting. The renderer centers the item pivot on the look-direction centerline, 0.38 blocks behind the player. Both pinned servers returned the expected position at yaw 0° and after stationary turns to ±90°. The model is diagonal, so the blade sits to one side of its pivot. During a turn, the visible torso can lag behind the look direction and the pivot can swing toward either shoulder. [Standing reference](evidence/s31/paper-back-standing.png) · [Stationary turn reference](evidence/s31/paper-back-turned.png)

A local 1.21.11 protocol client sent straight-line movement at 4.32 and 5.61 blocks per second. Immediately before each movement packet, the client sampled its next position against the latest display position it had received, subtracting the intended 0.38-block offset. Peak extra gaps were 0.43 blocks walking and 0.28 sprinting on Paper, and 0.22 walking and 0.56 sprinting on Spigot. Packet timing varied between runs on the two servers. The display settled within 0.002 blocks of its expected anchor after stopping in every case. These are packet position samples. The vanilla client also interpolates display movement over one tick. Replay sharp turns in both directions, sprint acceleration and stopping in the S3.4 renderer comparison. [M2 renderer checks](../mvp/sprint3.md#server-and-vanilla-client-exit-checks)

The solo playtester also reported trailing at walking speed and misalignment at both anchors while crouching. The S3.1 renderer teleports a separate entity to a fixed height above the player's feet, so the height remains the same through the crouch. Check entry into and recovery from crouching on both anchors in the S3.4 comparison. [Renderer source](../../test-consumer/src/main/java/dev/pandadevx/core/testconsumer/RealDisplayBaseline.java)

The solo playtester also saw their axe enter the first-person view when looking down. S3.1 spawns a regular world entity visible to the wearer. In S3.4, record whether each anchor enters the wearer's view while looking up and down in first person, and whether it remains visible to the wearer in third person and to a separate viewer. [Renderer design](../architecture/architecture.md#5-packet-and-virtual-entity-design)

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
