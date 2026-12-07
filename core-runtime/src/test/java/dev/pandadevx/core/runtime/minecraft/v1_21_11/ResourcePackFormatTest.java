package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.api.NamespacedKeys;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResourcePackFormatTest {
    private final ResourcePackFormat format = new ResourcePackFormat();

    @Test
    void buildsPackMetadataFor12111() {
        assertEquals("1.21.11", format.minecraftVersion());
        assertEquals(75, format.packFormat());

        JsonObject pack = format.packMetadata("Test Pack").getAsJsonObject("pack");
        assertEquals("Test Pack", pack.get("description").getAsString());
        assertEquals(75, pack.get("pack_format").getAsInt());
        assertEquals(List.of(75, 0), toInts(pack.getAsJsonArray("min_format")));
        assertEquals(List.of(75, 0), toInts(pack.getAsJsonArray("max_format")));
    }

    @Test
    void emits12111ItemModelDefinitionsInSortedArchiveOrder() {
        ModelAsset second = new ModelAsset(NamespacedKeys.parse("zeta:item/cape"), "{}");
        ModelAsset first = new ModelAsset(NamespacedKeys.parse("alpha:item/pack"), "{}");

        Map<String, JsonObject> definitions = format.itemDefinitions(List.of(second, first));
        assertEquals(List.of("assets/alpha/items/item/pack.json", "assets/zeta/items/item/cape.json"),
                List.copyOf(definitions.keySet()));

        JsonObject model = definitions.get("assets/alpha/items/item/pack.json").getAsJsonObject("model");
        assertEquals("minecraft:model", model.get("type").getAsString());
        assertEquals("alpha:item/pack", model.get("model").getAsString());
    }

    private static List<Integer> toInts(JsonArray array) {
        return List.of(array.get(0).getAsInt(), array.get(1).getAsInt());
    }
}
