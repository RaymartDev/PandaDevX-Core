package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetService.AllocatedGlyph;
import dev.pandadevx.core.api.AssetService.AssetSnapshot;
import dev.pandadevx.core.api.AssetService.GlyphAsset;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.api.AssetService.PackDeliveryStatus;
import dev.pandadevx.core.api.AssetService.PackInfo;
import dev.pandadevx.core.api.AssetService.PlayerPackState;
import dev.pandadevx.core.api.AssetService.RegistrationState;
import dev.pandadevx.core.api.AssetService.Scope;
import dev.pandadevx.core.api.AssetService.TextureAsset;
import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.platform.PackDelivery;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultAssetServiceTest {
    private static final byte[] PNG_BYTES = new byte[] {
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    };

    @TempDir
    Path tempDir;

    @Test
    void registersValidAssetsAcrossContributorsAndSealsSnapshot() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Plugin alpha = stubPlugin("AlphaPlugin", true);
        Plugin beta = stubPlugin("BetaPlugin", true);

        NamespacedKey baseModelId = NamespacedKeys.parse("alpha:item/base_pack");
        NamespacedKey packTextureId = NamespacedKeys.parse("alpha:item/traveler_pack");
        NamespacedKey packModelId = NamespacedKeys.parse("beta:item/traveler_pack");
        NamespacedKey guiTextureId = NamespacedKeys.parse("beta:gui/backpack_bg");
        NamespacedKey guiGlyphId = NamespacedKeys.parse("beta:gui/backpack_bg");

        try (Scope alphaScope = service.openScope(alpha);
             Scope betaScope = service.openScope(beta)) {
            alphaScope.registerTexture(new TextureAsset(packTextureId, PNG_BYTES));
            alphaScope.registerModel(new ModelAsset(baseModelId, """
                    {"parent": "minecraft:item/generated"}
                    """));

            betaScope.registerTexture(new TextureAsset(guiTextureId, PNG_BYTES));
            betaScope.registerModel(new ModelAsset(packModelId, """
                    {
                      "parent": "alpha:item/base_pack",
                      "textures": {
                        "layer0": "alpha:item/traveler_pack",
                        "particle": "#layer0"
                      }
                    }
                    """));
            betaScope.registerGlyph(new GlyphAsset(guiGlyphId, guiTextureId, 13, 16));

            assertEquals(RegistrationState.OPEN, service.registrationState());
            assertTrue(service.snapshot().isEmpty());

            AssetSnapshot snapshot = service.seal();
            assertEquals(RegistrationState.SEALED, service.registrationState());
            assertEquals(snapshot, service.snapshot().orElseThrow());
            assertEquals(2, snapshot.textures().size());
            assertEquals(2, snapshot.models().size());
            assertEquals(1, snapshot.glyphs().size());

            AllocatedGlyph allocated = snapshot.glyph(guiGlyphId).orElseThrow();
            assertEquals(0xE000, allocated.codepoint());
            assertEquals("\\ue000", allocated.unicodeEscape());
            assertEquals("\uE000", allocated.character());
        }

        // Closing scopes after seal must not alter the sealed snapshot.
        assertEquals(1, service.snapshot().orElseThrow().glyphs().size());
    }

    @Test
    void rejectsConflictingIdsAcrossPlugins() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Plugin alpha = stubPlugin("AlphaPlugin", true);
        Plugin beta = stubPlugin("BetaPlugin", true);

        NamespacedKey texId = NamespacedKeys.parse("shared:item/sword");
        NamespacedKey modelId = NamespacedKeys.parse("shared:item/sword");
        NamespacedKey glyphId = NamespacedKeys.parse("shared:icon/sword");

        Scope alphaScope = service.openScope(alpha);
        Scope betaScope = service.openScope(beta);

        alphaScope.registerTexture(new TextureAsset(texId, PNG_BYTES));
        AssetValidationException texConflict = assertThrows(AssetValidationException.class,
                () -> betaScope.registerTexture(new TextureAsset(texId, PNG_BYTES)));
        assertTrue(texConflict.offendingKeys().contains(texId.toString()));
        assertTrue(texConflict.getMessage().contains("AlphaPlugin"));

        alphaScope.registerModel(new ModelAsset(modelId, "{\"parent\": \"item/generated\"}"));
        AssetValidationException modelConflict = assertThrows(AssetValidationException.class,
                () -> betaScope.registerModel(new ModelAsset(modelId, "{\"parent\": \"item/generated\"}")));
        assertTrue(modelConflict.offendingKeys().contains(modelId.toString()));

        alphaScope.registerGlyph(new GlyphAsset(glyphId, texId, 8, 8));
        AssetValidationException glyphConflict = assertThrows(AssetValidationException.class,
                () -> betaScope.registerGlyph(new GlyphAsset(glyphId, texId, 8, 8)));
        assertTrue(glyphConflict.offendingKeys().contains(glyphId.toString()));
    }

    @Test
    void rejectsPathTraversalInModelJsonReferences() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Plugin alpha = stubPlugin("AlphaPlugin", true);
        Scope scope = service.openScope(alpha);

        ModelAsset badParent = new ModelAsset(
                NamespacedKeys.parse("alpha:item/bad_parent"),
                "{\"parent\": \"alpha:../../outside\"}");
        AssetValidationException parentError = assertThrows(AssetValidationException.class,
                () -> scope.registerModel(badParent));
        assertTrue(parentError.offendingKeys().contains("alpha:item/bad_parent"));
        assertTrue(parentError.offendingKeys().contains("alpha:../../outside"));

        ModelAsset badTexture = new ModelAsset(
                NamespacedKeys.parse("alpha:item/bad_texture"),
                "{\"textures\": {\"layer0\": \"alpha:item/../../../secret\"}}");
        AssetValidationException textureError = assertThrows(AssetValidationException.class,
                () -> scope.registerModel(badTexture));
        assertTrue(textureError.offendingKeys().contains("alpha:item/bad_texture"));
        assertTrue(textureError.offendingKeys().contains("alpha:item/../../../secret"));
    }

    @Test
    void rejectsMissingTextureAndModelReferencesWithOffendingKeysWithoutSealing() {
        Path storePath = tempDir.resolve("glyphs.json");
        DefaultAssetService service = newService(storePath);
        Plugin alpha = stubPlugin("AlphaPlugin", true);
        Scope scope = service.openScope(alpha);

        scope.registerModel(new ModelAsset(
                NamespacedKeys.parse("alpha:item/broken_pack"),
                """
                {
                  "parent": "alpha:item/missing_parent",
                  "textures": {
                    "layer0": "alpha:item/missing_tex"
                  }
                }
                """));
        scope.registerGlyph(new GlyphAsset(
                NamespacedKeys.parse("alpha:gui/broken_icon"),
                NamespacedKeys.parse("alpha:gui/missing_gui_tex"),
                8, 8));

        AssetValidationException error = assertThrows(AssetValidationException.class, service::seal);
        assertTrue(error.offendingKeys().contains("alpha:item/broken_pack"));
        assertTrue(error.offendingKeys().contains("alpha:item/missing_parent"));
        assertTrue(error.offendingKeys().contains("alpha:item/missing_tex"));
        assertTrue(error.offendingKeys().contains("alpha:gui/broken_icon"));
        assertTrue(error.offendingKeys().contains("alpha:gui/missing_gui_tex"));

        // Failed seal must leave registration OPEN and not persist allocations.
        assertEquals(RegistrationState.OPEN, service.registrationState());
        assertTrue(service.snapshot().isEmpty());
        assertFalse(Files.exists(storePath));
    }

    @Test
    void rejectsCircularModelParentChain() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Scope scope = service.openScope(stubPlugin("AlphaPlugin", true));

        scope.registerModel(new ModelAsset(
                NamespacedKeys.parse("alpha:item/a"), "{\"parent\": \"alpha:item/b\"}"));
        scope.registerModel(new ModelAsset(
                NamespacedKeys.parse("alpha:item/b"), "{\"parent\": \"alpha:item/a\"}"));

        AssetValidationException error = assertThrows(AssetValidationException.class, service::seal);
        assertTrue(error.offendingKeys().contains("alpha:item/a"));
        assertTrue(error.offendingKeys().contains("alpha:item/b"));
        assertEquals(RegistrationState.OPEN, service.registrationState());
    }

    @Test
    void sealingClosesRegistrationWindowAndRejectsFurtherRegistration() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Plugin alpha = stubPlugin("AlphaPlugin", true);
        Scope openBeforeSeal = service.openScope(alpha);

        service.seal();

        assertThrows(IllegalStateException.class, () -> service.openScope(alpha));
        assertThrows(IllegalStateException.class,
                () -> openBeforeSeal.registerTexture(new TextureAsset(
                        NamespacedKeys.parse("alpha:item/late"), PNG_BYTES)));
        assertThrows(IllegalStateException.class, service::seal);
    }

    @Test
    void closingScopeBeforeSealReleasesPendingRegistrations() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Plugin alpha = stubPlugin("AlphaPlugin", true);
        Plugin beta = stubPlugin("BetaPlugin", true);
        NamespacedKey texId = NamespacedKeys.parse("shared:item/reclaimable");

        Scope alphaScope = service.openScope(alpha);
        alphaScope.registerTexture(new TextureAsset(texId, PNG_BYTES));
        alphaScope.close();

        // Now beta can register the same key cleanly.
        Scope betaScope = service.openScope(beta);
        betaScope.registerTexture(new TextureAsset(texId, PNG_BYTES));
        AssetSnapshot snapshot = service.seal();
        assertTrue(snapshot.textures().containsKey(texId));
    }

    @Test
    void notifiesSealListenersWithTheSealedSnapshotOnlyOnSuccess() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        List<AssetSnapshot> sealed = new ArrayList<>();
        service.onSealed(sealed::add);
        Scope scope = service.openScope(stubPlugin("AlphaPlugin", true));
        scope.registerModel(new ModelAsset(NamespacedKeys.parse("alpha:item/a"), "{\"parent\": \"alpha:item/missing\"}"));

        assertThrows(AssetValidationException.class, service::seal);
        assertTrue(sealed.isEmpty());

        scope.close();
        AssetSnapshot snapshot = service.seal();
        assertEquals(List.of(snapshot), sealed);
    }

    @Test
    void rejectsDisabledOwnerPlugin() {
        DefaultAssetService service = newService(tempDir.resolve("glyphs.json"));
        Plugin disabled = stubPlugin("DisabledPlugin", false);
        assertThrows(IllegalStateException.class, () -> service.openScope(disabled));
    }

    @Test
    void persistsStableGlyphCodepointsAcrossReloadsAndContributorAdditions() {
        Path storePath = tempDir.resolve("assets").resolve("glyph-allocations.json");
        NamespacedKey texAlpha = NamespacedKeys.parse("alpha:gui/a");
        NamespacedKey texBeta = NamespacedKeys.parse("beta:gui/b");
        NamespacedKey texGamma = NamespacedKeys.parse("gamma:gui/c");
        NamespacedKey texDelta = NamespacedKeys.parse("delta:gui/d");

        // Reload 1: beta and gamma register.
        DefaultAssetService cycle1 = newService(storePath);
        try (Scope scope = cycle1.openScope(stubPlugin("FirstPlugin", true))) {
            scope.registerTexture(new TextureAsset(texBeta, PNG_BYTES));
            scope.registerTexture(new TextureAsset(texGamma, PNG_BYTES));
            scope.registerGlyph(new GlyphAsset(texBeta, texBeta, 8, 8));
            scope.registerGlyph(new GlyphAsset(texGamma, texGamma, 8, 8));
            AssetSnapshot snap1 = cycle1.seal();
            assertEquals(0xE000, snap1.glyphCodepoint(texBeta).orElseThrow());
            assertEquals(0xE001, snap1.glyphCodepoint(texGamma).orElseThrow());
        }
        cycle1.close();

        // Reload 2: alpha is added BEFORE beta and gamma. Existing codepoints must stay identical.
        DefaultAssetService cycle2 = newService(storePath);
        try (Scope alphaScope = cycle2.openScope(stubPlugin("AlphaPlugin", true));
             Scope firstScope = cycle2.openScope(stubPlugin("FirstPlugin", true))) {
            alphaScope.registerTexture(new TextureAsset(texAlpha, PNG_BYTES));
            alphaScope.registerGlyph(new GlyphAsset(texAlpha, texAlpha, 8, 8));

            firstScope.registerTexture(new TextureAsset(texBeta, PNG_BYTES));
            firstScope.registerTexture(new TextureAsset(texGamma, PNG_BYTES));
            firstScope.registerGlyph(new GlyphAsset(texBeta, texBeta, 8, 8));
            firstScope.registerGlyph(new GlyphAsset(texGamma, texGamma, 8, 8));

            AssetSnapshot snap2 = cycle2.seal();
            assertEquals(0xE000, snap2.glyphCodepoint(texBeta).orElseThrow());
            assertEquals(0xE001, snap2.glyphCodepoint(texGamma).orElseThrow());
            assertEquals(0xE002, snap2.glyphCodepoint(texAlpha).orElseThrow());
        }
        cycle2.close();

        // Reload 3: FirstPlugin temporarily absent, DeltaPlugin joins -> delta must not steal U+E000 or U+E001.
        DefaultAssetService cycle3 = newService(storePath);
        try (Scope alphaScope = cycle3.openScope(stubPlugin("AlphaPlugin", true));
             Scope deltaScope = cycle3.openScope(stubPlugin("DeltaPlugin", true))) {
            alphaScope.registerTexture(new TextureAsset(texAlpha, PNG_BYTES));
            alphaScope.registerGlyph(new GlyphAsset(texAlpha, texAlpha, 8, 8));
            deltaScope.registerTexture(new TextureAsset(texDelta, PNG_BYTES));
            deltaScope.registerGlyph(new GlyphAsset(texDelta, texDelta, 8, 8));

            AssetSnapshot snap3 = cycle3.seal();
            assertEquals(0xE002, snap3.glyphCodepoint(texAlpha).orElseThrow());
            assertEquals(0xE003, snap3.glyphCodepoint(texDelta).orElseThrow());
            assertTrue(snap3.glyphCodepoint(texBeta).isEmpty());
        }
        cycle3.close();

        // Reload 4: FirstPlugin returns -> beta and gamma still get their original U+E000 and U+E001.
        DefaultAssetService cycle4 = newService(storePath);
        try (Scope firstScope = cycle4.openScope(stubPlugin("FirstPlugin", true))) {
            firstScope.registerTexture(new TextureAsset(texBeta, PNG_BYTES));
            firstScope.registerTexture(new TextureAsset(texGamma, PNG_BYTES));
            firstScope.registerGlyph(new GlyphAsset(texBeta, texBeta, 8, 8));
            firstScope.registerGlyph(new GlyphAsset(texGamma, texGamma, 8, 8));

            AssetSnapshot snap4 = cycle4.seal();
            assertEquals(0xE000, snap4.glyphCodepoint(texBeta).orElseThrow());
            assertEquals(0xE001, snap4.glyphCodepoint(texGamma).orElseThrow());
        }
        cycle4.close();
    }

    @Test
    void delegatesPackDeliveryQueriesAndReturnsUnavailableAfterClose() {
        UUID playerId = UUID.randomUUID();
        String rev = "0123456789abcdef0123456789abcdef01234567";
        PackInfo info = new PackInfo(rev, 256L, 75, true);
        PlayerPackState loaded = new PlayerPackState(playerId, rev, PackDeliveryStatus.LOADED);
        PackDelivery stubDelivery = new PackDelivery() {
            @Override
            public Optional<PackInfo> activePack() {
                return Optional.of(info);
            }

            @Override
            public PlayerPackState packState(UUID id) {
                return playerId.equals(id) ? loaded : new PlayerPackState(id, null, PackDeliveryStatus.UNAVAILABLE);
            }

            @Override
            public boolean hasLoadedPack(UUID id) {
                return playerId.equals(id);
            }

            @Override
            public boolean deliverPack(Player player) {
                return true;
            }
        };
        Player stubPlayer = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (instance, method, args) -> null);

        DefaultAssetService service = new DefaultAssetService(
                new JsonGlyphAllocationStore(tempDir.resolve("glyphs.json")),
                new DeterministicGlyphAllocator(),
                stubDelivery,
                () -> { });

        assertEquals(Optional.of(info), service.activePack());
        assertEquals(loaded, service.packState(playerId));
        assertTrue(service.hasLoadedPack(playerId));
        assertTrue(service.deliverPack(stubPlayer));

        service.close();
        assertTrue(service.activePack().isEmpty());
        assertEquals(PackDeliveryStatus.UNAVAILABLE, service.packState(playerId).status());
        assertFalse(service.hasLoadedPack(playerId));
        assertFalse(service.deliverPack(stubPlayer));
    }

    private DefaultAssetService newService(Path storePath) {
        return new DefaultAssetService(
                new JsonGlyphAllocationStore(storePath),
                new DeterministicGlyphAllocator(),
                () -> {});
    }

    private static Plugin stubPlugin(String name, boolean enabled) {
        return (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[] {Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "isEnabled" -> enabled;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> name;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
