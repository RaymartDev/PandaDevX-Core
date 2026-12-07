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

## Next in M3

- **S4.2 (`0.3.2`)**: Version-specific Minecraft 1.21.11 resource pack compiler consuming `AssetSnapshot` on the bounded async worker executor (deterministic ZIP + SHA-1 + immutable manifest).
- **S4.3 (`0.3.3`)**: Validated `pack` config in `config.yml`, external URL delivery, and per-player `PlayerResourcePackStatusEvent` tracking.
- **S4.4 (`0.3.4`)**: `ItemService` fluent builder, 1.21.11 item model binding, PDC identity, versioned serialization, and custom-item passenger attachments.
