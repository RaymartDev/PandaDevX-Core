# Visual Transport & Virtual Displays Memory (M2)

Compact subsystem memory for Sprint 3 (`0.2.2`–`0.3.0`, `CORE-03`, `CORE-04`, `CORE-05`). Read this before changing `VirtualDisplayService`, packet metadata encoding, player attachments, or versioned Minecraft adapters.

## Internal PacketEvents adapter (`CORE-03`)

- [PacketEventsDisplayTransport.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/packet/PacketEventsDisplayTransport.java), [DisplayMetadataCodec.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/packet/DisplayMetadataCodec.java), [DisplayTransform.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/packet/DisplayTransform.java), [DisplayUpdate.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/packet/DisplayUpdate.java).
- PacketEvents types stay strictly internal to `core-runtime` (verified by `:core-api:verifyApiBoundary`).
- Registers one PacketEvents listener per runtime enable cycle; internal scopes match `(viewerUUID, entityId)` captured on the server thread and pass immutable values to callbacks. Four fixed counters track submissions, observations, modifications, and cancellations.

## Versioned Minecraft 1.21.11 adapters

- [MinecraftVersionAdapters.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/minecraft/MinecraftVersionAdapters.java) selects the active codec and geometry on startup.
- `dev.pandadevx.core.runtime.minecraft.v1_21_11`:
  - [ItemDisplayMetadata.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/minecraft/v1_21_11/ItemDisplayMetadata.java): encodes 1.21.11 `ItemDisplay` metadata indices, including 1-tick transform interpolation (`INTERPOLATION_DELAY = 0`, `INTERPOLATION_DURATION = 1`, omitted on initial spawn).
  - [PlayerAttachments.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/minecraft/v1_21_11/PlayerAttachments.java): 1.21.11 passenger mount origin and pose offsets (zero NMS reflection).

## Per-viewer displays & passenger attachments (`CORE-04`, `CORE-05`)

- **Public API**: [VirtualDisplayService.java](../../core-api/src/main/java/dev/pandadevx/core/api/VirtualDisplayService.java) (`openScope(Plugin)`, `create`, `createAttachment(..., WearerVisibility)`, `Appearance`, `Display`).
  - `WearerVisibility`: `HIDDEN` (default, zero first-person obstruction), `PITCH_CULLED` (shows in F5 at level standing/sneaking pitch; hides on steep pitch, swimming, or gliding), `ALWAYS`.
- **Runtime**: [BukkitVirtualDisplayService.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/display/BukkitVirtualDisplayService.java), [AttachmentFrame.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/display/AttachmentFrame.java), [WearerVisibilityPolicy.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/display/WearerVisibilityPolicy.java).
  - Eligibility is keyed by viewer UUID on the logical handle and persists across reconnects; each active spawn binds to one PacketEvents connection and allocates a collision-checked entity ID.
  - One server-thread task reconciles up to **256** eligible `(display, viewer)` pairs per tick against Bukkit's native entity tracker. Quit, world change, and respawn discard stale spawn state.
  - **Selected renderer (`0.3.0`)**: client-mounted virtual **passenger** is the sole attachment path. Spawn → initial metadata (no interpolation) → merge virtual ID into the viewer's carrier passenger list (preserving real passengers & coexisting with ProtocolLib). Subsequent transform updates use 1-tick interpolation and synced `Location#getYaw()` with clamped pitch for `SWIMMING` and `FALL_FLYING`.
  - **Custom items (`0.3.4`)**: `Appearance` accepts an optional `NamespacedKey itemModel` and `Appearance.ofItem(ItemDefinition, ...)`. `ItemDisplayMetadata` encodes/decodes explicit `ComponentTypes.ITEM_MODEL` patches on protocol `ItemStack`s, and `BukkitVirtualDisplayService` selects precomputed custom vs. vanilla `DisplayUpdate` metadata per viewer via `assets::hasLoadedPack` (clean vanilla fallback when pack is unavailable/pending/declined; automatic upgrade on load).
