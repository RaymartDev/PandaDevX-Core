# Assets & Custom Items Memory (M3)

Compact subsystem memory for Sprint 4 (`CORE-06`, `CORE-07`, `CORE-08`). Read this before working on `AssetService`, pack compilation, pack delivery, or `ItemService`.

## Implemented: S4.1 — Asset registry and deterministic glyph allocation (`0.3.1`)

- **Public API (`core-api`)**:
  - [AssetService.java](../../core-api/src/main/java/dev/pandadevx/core/api/AssetService.java): exposed via `PandaCore#assets()`. States: `RegistrationState` (`OPEN`, `SEALED`, `CLOSED`).
  - Plugin-owned `Scope` via `openScope(Plugin owner)` with `registerTexture(TextureAsset)`, `registerModel(ModelAsset)`, `registerGlyph(GlyphAsset)`, `close()`.
  - Immutable records: `TextureAsset` (validates 8-byte PNG signature, defensive copies `byte[]`, value equality), `ModelAsset` (non-blank JSON), `GlyphAsset` (`font` defaults to `pandacore:default`, `height > 0`, `ascent <= height`), `AllocatedGlyph` (`codepoint`, `character()`, `unicodeEscape()`), `AssetSnapshot` (unmodifiable deterministically sorted maps + `glyph(id)` / `glyphCodepoint(id)`).
  - [AssetKeys.java](../../core-api/src/main/java/dev/pandadevx/core/api/AssetKeys.java): single source of truth for resource-location parsing and path-traversal rejection (rejects `.`, `..`, `/...`, `.../ `, `//`, `\`, invalid chars). Unqualified paths default to `minecraft:`.
  - [AssetValidationException.java](../../core-api/src/main/java/dev/pandadevx/core/api/AssetValidationException.java): carries `List<String> offendingKeys()`.
- **Runtime (`core-runtime` — `dev.pandadevx.core.runtime.asset`)**:
  - [DefaultAssetService.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/DefaultAssetService.java): enforces server-thread guard, per-kind ID uniqueness (textures, models, glyphs may share keys across kinds), immediate model JSON validation on registration, scope cleanup on `PluginDisableEvent` (only removes pending entries while `OPEN`; post-seal close does not mutate `AssetSnapshot`), and automatic `seal()` on `ServerLoadEvent` if still `OPEN`.
  - [ModelReferenceExtractor.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/ModelReferenceExtractor.java): uses Gson to validate model JSON and extract `parent` and `textures` (skipping `#variable` references). Cross-references to non-`minecraft:` textures/models and parent cycles are checked atomically in `seal()` before touching disk or changing state.
  - [DeterministicGlyphAllocator.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/DeterministicGlyphAllocator.java): allocates BMP PUA `U+E000..U+F7FF` (6,144 codepoints, leaving `U+F800..U+F8FF` free for S4.2 spacing glyphs). Existing allocations (including temporarily absent contributors) are preserved unchanged; new glyph IDs are sorted lexicographically.
  - [JsonGlyphAllocationStore.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/JsonGlyphAllocationStore.java): persists `<dataFolder>/assets/glyph-allocations.json` with `schemaVersion: 1`, sorted keys, `U+XXXX` strings, and atomic temp-file move.
- **Plugin wiring**: [PandaCorePlugin.java](../../core-plugin/src/main/java/dev/pandadevx/core/plugin/PandaCorePlugin.java) constructs and starts `DefaultAssetService` inside `runtime.start(...)` before publishing `PandaCore`.

## Implemented: S4.2 — Version-specific resource pack compiler (`0.3.2`)

- **Versioned format (`runtime.minecraft.v1_21_11`)**:
  - [ResourcePackLayout.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/ResourcePackLayout.java) + [ResourcePackFormat.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/minecraft/v1_21_11/ResourcePackFormat.java) (selected via `MinecraftVersionAdapters#resourcePackLayout()`): owns all 1.21.11-specific pack schemas — `packMetadata(description)` (`pack_format: 75`, `min_format`/`max_format: [75, 0]`) and `itemDefinitions(models)` (`assets/<ns>/items/<path>.json` with `type: "minecraft:model"`). `ResourcePackCompiler` stays version-agnostic.
- **Compiler & validation (`dev.pandadevx.core.runtime.asset`)**:
  - [ResourcePackCompiler.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/ResourcePackCompiler.java): pure, thread-safe compiler from `AssetSnapshot` → deterministic `STORED` ZIP (`2000-01-01T00:00` fixed entry timestamps, sorted entries, SHA-1 hex digest) written atomically to `<dataFolder>/pack/pandacore-<sha1>.zip`. Leaves existing identical revisions untouched and never overwrites previous revision files on rebuild.
  - Emits `pack.mcmeta`, `assets/<ns>/textures/<path>.png`, `assets/<ns>/models/<path>.json`, 1.21.11 item model definitions at `assets/<ns>/items/<path>.json` (`type: "minecraft:model"`), and `assets/<ns>/font/<path>.json` bitmap providers + `pandacore:default` spacing provider.
  - [SpacingGlyphs.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/SpacingGlyphs.java): emits power-of-two negative (`U+F800..U+F80A`, `-1..-1024`) and positive (`U+F810..U+F81A`, `+1..+1024`) space advances in `pandacore:default`, outside the `U+E000..U+F7FF` allocator range.
  - [PngValidator.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/PngValidator.java): verifies PNG signature, leading 13-byte `IHDR` with positive dimensions, per-chunk CRC-32, and terminating `IEND`.
  - [AssetReferenceValidator.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/AssetReferenceValidator.java): shared cross-reference and parent-cycle validator used by both `DefaultAssetService#seal()` and `ResourcePackCompiler`. Rejects `minecraft:` namespace overrides and duplicate glyph codepoints without leaving partial files on disk.
  - [PackManifest.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/PackManifest.java): immutable `(sha1, sizeBytes, packFormat, entries, archive)` + `sha1Bytes()`.
- **Async execution & plugin wiring**:
  - [PackBuildService.java](../../core-runtime/src/main/java/dev/pandadevx/core/runtime/asset/PackBuildService.java): owns a `TaskScope` from `SchedulerService`, runs `ResourcePackCompiler#write` on the bounded worker thread, publishes the latest `PackManifest` in an `AtomicReference` on completion, supersedes stale rebuilds by generation counter, and discards post-close completions.
  - [PandaCorePlugin.java](../../core-plugin/src/main/java/dev/pandadevx/core/plugin/PandaCorePlugin.java) starts `PackBuildService` and hooks `assets.onSealed(snapshot -> packs.rebuild(snapshot, this::reportPackBuild))`.

## Next in M3

- **S4.3 (`0.3.3`)**: Validated `pack` config in `config.yml`, external URL delivery, and per-player `PlayerResourcePackStatusEvent` tracking.
- **S4.4 (`0.3.4`)**: `ItemService` fluent builder, 1.21.11 item model binding, PDC identity, versioned serialization, and custom-item passenger attachments.
