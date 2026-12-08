# PandaCore changelog

## 0.3.4 — Custom item registry, model binding and serialization

- Expose `ItemService` on `PandaCore#items()` with plugin-owned scopes, a fluent `ItemDefinition.Builder`, immutable definitions returning defensive-copy `ItemStack` templates, PDC type/instance/schema identity backed by `ItemIdentityStore`, and pack-aware vanilla fallback helpers (`createVanillaFallback`, `createItemFor`, `applyVisualFor`).
- Isolate Minecraft 1.21.11 `minecraft:item_model` binding behind `ItemModelBinder` (`runtime.minecraft.v1_21_11.ItemModelBinding`), selected centrally via `MinecraftVersionAdapters#itemModelBinder()`.
- Add versioned JSON item serialization (`schemaVersion = 1` via `ItemSerializer`) preserving type, instance UUID, bound model, anvil renames, lore, flags, and Bukkit metadata while rejecting malformed or unsupported inputs with field-specific errors.
- Support custom item models on `VirtualDisplayService.Appearance` (`Appearance.ofItem(ItemDefinition, ...)`), encoding explicit `ComponentTypes.ITEM_MODEL` patches in `ItemDisplayMetadata` and resolving custom vs. vanilla fallback metadata per viewer via `AssetService#hasLoadedPack(UUID)`.

## 0.3.3 — External pack delivery and per-player status tracking

- Add validated `pack` configuration (`enabled`, external `url` with optional `{sha1}` placeholder, optional `prompt`, `required`) to `config.yml` with strict startup validation that names the file and offending key on failure.
- Deliver compiled resource pack revisions additively via `Player#addResourcePack` keyed by a deterministic per-revision UUID (`BukkitPackDeliveryService`) so unrelated server packs are preserved, removing stale PandaCore revisions on rebuild.
- Track `PlayerResourcePackStatusEvent` per player UUID and pack revision (ignoring unrelated pack UUIDs and stale revisions), clean up on disconnect/shutdown, and expose `activePack()`, `packState(UUID)`, `hasLoadedPack(UUID)`, and `deliverPack(Player)` on `AssetService` for clean vanilla fallback.

## 0.3.2 — Version-specific resource pack compiler

- Compile sealed `AssetSnapshot`s off the server thread via a bounded `TaskScope` worker (`PackBuildService` + `ResourcePackCompiler`) into deterministic `STORED` Minecraft Java 1.21.11 ZIP archives (`plugins/PandaCore/pack/pandacore-<sha1>.zip`) with an immutable `PackManifest`.
- Emit `pack.mcmeta` (`pack_format: 75`, `min_format`/`max_format: [75, 0]`), `assets/<ns>/items/<path>.json` item model definitions, model JSONs, PNG textures, bitmap font providers, and `pandacore:default` power-of-two spacing glyphs (`U+F800..U+F81A`).
- Validate PNG chunk structure/CRCs, cross-references, duplicate glyph codepoints, and `minecraft:` namespace overrides before writing atomically so invalid inputs leave no partial files and rebuilds never mutate prior revisions.

## 0.3.1 — Asset registry and deterministic glyph allocation

- Expose `AssetService` on `PandaCore#assets()` with an explicit startup registration window (`OPEN` → `SEALED` → `CLOSED`), plugin-owned registration scopes, and immutable `AssetSnapshot` output.
- Register namespaced PNG textures, Minecraft model JSON definitions, and bitmap font glyphs with strict path-traversal rejection (`AssetKeys`), per-kind ID conflict checks, and atomic cross-reference and parent-cycle validation on `seal()`.
- Allocate BMP Private Use Area (`U+E000..U+F7FF`) glyph codepoints deterministically and persist them to `plugins/PandaCore/assets/glyph-allocations.json` (`schemaVersion: 1`) so existing codepoints remain stable across reloads and contributor changes.

## 0.3.0 — Sprint 3 visual transport

- Add owner-scoped virtual item displays for selected viewers. Track eligibility and protocol entity IDs across range, world and connection changes, and remove displays when their owner closes.
- Add virtual passenger and movement prototypes for back and head attachments. Keep the real `ItemDisplay` in the test consumer as the visual reference.
- Select display metadata and attachment geometry for Minecraft 1.21.11 during startup. Bukkit and PacketEvents remain server-provided dependencies.

## 0.2.2 — Sprint 3 development

- Add a real golden-axe `ItemDisplay` as the reference for the test consumer's back and head anchors.
- Add an internal PacketEvents adapter for sending, observing, modifying and cancelling ItemDisplay updates with owner-scoped listeners and packet counters.

## 0.2.0 — M1 runtime

- Publish the Bukkit service with validated runtime configuration, startup rollback, and owner-scoped scheduling and listeners.
- Provide MiniMessage player messages and persistent item identity on Paper and Spigot.
- Verified the combined runtime on Minecraft 1.21.11 with Paper 132 and Spigot 4598, using Java 21 and PacketEvents 2.14.0.

## 0.1.4 — Shared text and item identity

- Send styled MiniMessage templates on Paper and Spigot with literal placeholders for user input.
- Validate namespaced keys and round-trip item type and optional instance UUID through persistent metadata. Identity survives renaming and writes preserve other metadata.

## 0.1.3 — Owner-scoped scheduling

- Expose delayed server-thread callbacks, bounded background work and Bukkit listener registrations through independently closeable plugin scopes.
- Cancel pending work on scope closure or plugin disable, discard late worker completions and report worker queue saturation to the caller.

## 0.1.2 — Runtime configuration

- Create `plugins/PandaCore/config.yml` on first startup. Load the worker queue capacity as a bounded integer before publishing the service.
- Log the effective capacity on startup. Invalid settings identify the configuration file and key or YAML location so an operator can correct the file and restart.

## 0.1.1 — Sprint 2 development

- Publish the PandaCore facade through Bukkit after checking the enabled PacketEvents version. Withdraw the provider on shutdown and roll back partial startup in reverse acquisition order.
- Add a dependent test plugin that resolves the facade from the server using the separate API JAR.

## 0.1.0 — Sprint 1 bootstrap

- Established the five-module Java 21 build with Gradle 9.5.1 and GitHub Actions.
- Packaged the Bukkit plugin entry point and a separate API JAR. Public API contracts are scheduled for Sprint 2.
- Verified clean startup and shutdown on Minecraft 1.21.11 Paper build 132 and Spigot build 4598 with PacketEvents 2.14.0. Both loaders reported the missing dependency when PacketEvents was absent.
