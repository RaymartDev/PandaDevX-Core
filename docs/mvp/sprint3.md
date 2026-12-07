# Sprint 3 — Build the M2 visual transport

Starting from the `0.2.0` runtime, give the existing test consumer an owner-scoped way to show a vanilla item at a player's back or head to selected viewers. Start with S3.1. Use the same item, anchors and movement sequence throughout so that each renderer can be compared with a real Bukkit `ItemDisplay`. [MVP requirements CORE-03 through CORE-05](MVP.md#3-functional-requirements) · [Packet and virtual entity design](../architecture/architecture.md#5-packet-and-virtual-entity-design)

## Implementation order

- [x] **S3.1 — Establish the real display baseline (CORE-05).** Requires M1. Extend the test consumer to create, reposition and remove an owned real `ItemDisplay` using the shared Bukkit API. Use a recognizable asymmetric vanilla item so a viewer can distinguish its orientation. Record the intended offsets and orientation for both anchors and retain this renderer as a fallback. [Verification and reference views](../brain/verification.md#s31-real-itemdisplay-baseline)
  **Acceptance.** On both pinned servers, observe each anchor on a vanilla client while the subject stands, turns and moves. Capture reference views and the real display count before creation, while active and after removal. Repeat removal and disable the consumer while a display is active. The item disappears and the entity count returns to baseline.

- [x] **S3.2 — Add the internal PacketEvents adapter (CORE-03, development build `0.2.2`).** Requires S3.1. Keep send, observe, modify and cancel operations, protocol-specific display metadata and fixed-size counters inside `core-runtime`. Register listeners under an owner. Read Bukkit world state on the server thread and pass immutable values to packet callbacks. [Verification and client captures](../brain/verification.md#s32-internal-packetevents-adapter)
  **Acceptance.** On a test viewer, send a display update for the pinned protocol, observe its delivery, change its item or transform, then cancel a subsequent update. Confirm the changed value appears and the cancelled value never appears. Check counter deltas against the scripted operations. Unrelated traffic and a second owner's listener continue normally after the first owner closes. Inject failure after listener registration and verify rollback unregisters it. Inspect the API JAR and consumer dependencies for PacketEvents type leakage.

- [x] **S3.3 — Track virtual displays per viewer (CORE-04, development build `0.2.3`).** Requires S3.2. Expose the domain operations the test consumer needs through the Bukkit-discovered facade. Keep the logical handle distinct from each viewer's temporary protocol ID. Spawn on eligible tracking entry, then apply item metadata and transforms. Destroy on exit. Reconcile visibility on join, range changes, teleport, world change, respawn and reconnect. [Verification](../brain/verification.md#s33-per-viewer-displays)
  **Acceptance.** With two vanilla viewers of one subject, grant visibility to one, swap eligibility, then move an eligible viewer out of range and back. Confirm in the packet trace that each eligible entry receives one spawn and its initial metadata and that each exit receives a destroy. Verify the server's world ItemDisplay count stays at baseline. Test an occupied ID, duplicate tracking notifications and an old session's delayed update after reconnect. Existing entities remain intact, the old mapping is gone and only the current session receives updates. Closing one owner twice leaves another owner's displays usable. Direct visual confirmation moves to S3.4 after the vanilla client crashed during window capture.

- [x] **S3.4 — Choose an attachment renderer (CORE-05, development build `0.2.4`).** Requires S3.1–S3.3. Prototype a virtual passenger for back and head anchors. Apply the passenger relationship after spawn and metadata. Merge against the current passenger list for that viewer on every relevant change. Update pose and body yaw through a shared bounded update loop with cached transforms. [Verification](../brain/verification.md#s34-attachment-renderer)
  **Acceptance.** Run the client and passenger checks below against the real reference and the prototype. On both pinned servers, use two vanilla viewers to visually confirm the [S3.3 eligibility swap and range exit and re-entry](#s33-selective-display-playtest) and the applicable tracking and session transitions below. Each eligible entry shows exactly one correctly initialized item, and each exit removes it. Select the passenger path only if it preserves real passengers, visibility and anchor behavior on both platforms. If it fails, exercise the real fallback with the same checks, including selective visibility. Try virtual movement updates if needed to meet the criteria. Record the observed failure, selected renderer, tradeoffs and evidence in the [decision log](../brain/decisions.md). Keep this slice open until a renderer passes.

- [x] **S3.5 — Verify the M2 candidate.** Requires S3.1–S3.4. Run the full wrapper build (`./gradlew.bat clean build` on Windows or `sh ./gradlew clean build` on macOS/Linux) and confirm CI passes on the candidate commit. Run the checks below with byte-identical candidate JARs. Check off each slice only after its acceptance passes.
  **Acceptance.** Record the commit, plugin SHA-256, toolchain, server/client and plugin versions, renderer, measurements and results in [verification](../brain/verification.md). For a pending check, name the missing prerequisite and the exact case to resume. M3 starts after the M2 build, tests and exit checks pass.

## S3.1 real display reference

Both anchors render a vanilla golden axe at half scale with a fixed billboard and the unmodified item model orientation. The display follows the subject's Bukkit location yaw with zero pitch and roll. With yaw zero, the subject faces positive Z and the back offset is toward negative Z.

| Anchor | Center relative to the subject's feet |
| --- | --- |
| Back | 1.25 blocks up and 0.38 blocks behind the horizontal heading |
| Head | 2.10 blocks up and centered horizontally |

Use the same candidate PandaCore and test-consumer JARs on the pinned Paper and Spigot servers with PacketEvents 2.14.0. For the isolated solo Paper setup, use the agent runbook. [Start, hand over and restart the fixture](../../runbook/s31-display-playtest.md)

1. With the vanilla viewer behind the subject, run `pandacoresmoke display count world` in the server console. Substitute the subject's world name as needed. Run `pandacoresmoke display back <player>` and count again. In a clean world the count goes from zero to one.
2. Capture the standing view, turn 90 degrees and walk a few blocks along the new heading. Capture the turned and moved views. Repeat in the other direction when checking torso alignment. During a stationary turn, the axe can shift toward either shoulder as the torso catches up. A temporary gap can appear during walking and sprinting. [Reference views and follow-up measurements](../brain/verification.md#s31-real-itemdisplay-baseline)
3. Run `pandacoresmoke display remove` twice and check the count. The second removal reports `No active reference ItemDisplay`, and the count returns to baseline. Run the same sequence with `pandacoresmoke display head <player>`. The axe should appear centered above the head.
4. With one anchor active, run `pandacoresmoke display disable`. Confirm the item vanishes on the viewer. Run `execute if entity @e[type=minecraft:item_display,tag=pandacore_s31]` from the console. `Test failed` is the expected result when zero reference displays remain. Restart to re-enable the consumer.

## S3.3 selective display playtest

Put the subject and two viewers in the same world within tracking range. Run the following commands from the console, substituting the connected player names.

```text
pandacoresmoke display count world
pandacoresmoke virtual back DisplaySubject ViewerA
pandacoresmoke virtual hide ViewerA
pandacoresmoke virtual show ViewerB
pandacoresmoke display count world
```

Viewer A should see the axe until eligibility transfers to viewer B. Move viewer B beyond tracking range, wait for the exit, then return to the subject and wait for the server to track it again. Compare both world entity counts. Run `pandacoresmoke virtual remove` twice to exercise cleanup. Use `head` in place of `back` to compare the other anchor.

For S3.4, append `passenger` or `movement` to the creation command and repeat the same audience steps. Use `pandacoresmoke display back <subject>` and `pandacoresmoke display head <subject>` for the real reference.

## Server and vanilla-client exit checks

Use Java 21, Gradle 9.5.1, Minecraft Java Edition 1.21.11, Paper 132 (`c5eb079`), Spigot `4598-Spigot-56165ca-d74c5d8` and PacketEvents 2.14.0. Install the candidate and matching test consumer on each server. Use a subject and two vanilla viewing sessions so visibility and passenger preservation can be checked simultaneously. [Verified M1 matrix](../brain/verification.md#s25-m1-runtime-candidate)

| Check | Procedure and passing observation |
| --- | --- |
| Anchor and pose | Compare both anchors with the reference during walking, sprint acceleration and stopping, body turns in both directions, sneaking, swimming and gliding. Record offsets and orientation at each transition, including return to standing. For the back anchor, check centering against the rendered torso and note any temporary gap during faster movement. The item follows the intended anchor and recovers after each pose. |
| Tracking and session changes | Teleport the subject and viewer, change worlds, respawn, disconnect and reconnect. Check each side of the transition. An eligible viewer sees exactly one item when tracking resumes. Ineligible viewers see none, and the previous world's display disappears. |
| Passenger coexistence | Mount and dismount a real passenger before and during attachment. Change the passenger list while attached, then detach. Check both viewers and the server's passenger list after each change. Repeat with a second packet plugin active, including a compatible ProtocolLib build for the coexistence check. Record the exact build and behavior exercised. Every legitimate passenger change survives and detaching removes only the attachment. |
| Teardown and restart | Disable the consumer and then, in a fresh run, PandaCore with active displays and pending updates. Check for visible remnants, retained IDs, tracked sessions, tasks and listeners. Repeat cleanup and restart. Counts return to baseline and a fresh attachment receives one stream of updates. |
| Bounded work | Replay the same idle, stationary and moving intervals for the real display and virtual passenger, and for the virtual movement renderer if implemented. Hold hardware, clients, settings, durations, viewer and attachment counts constant across renderers. Record server MSPT, CPU, memory or allocations, packet deliveries and client FPS separately. Change one attachment amid unrelated viewers and displays. Only tracked recipients receive updates, and unchanged state produces no repeat metadata. Exercise a burst beyond the per-tick budget and verify pending updates converge within the declared work limit per tick. Inspect recurring work for global scans and per-entity tasks. |

M2 uses vanilla items throughout. Asset compilation, pack delivery and the item registry begin in M3. The measurements here qualify the renderer on the pinned matrix and feed the later M6 comparison. [Milestones and release gates](MVP.md#4-implementation-milestones)
