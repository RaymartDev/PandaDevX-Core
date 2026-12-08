package dev.pandadevx.core.runtime.item;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.pandadevx.core.api.AssetKeys;
import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.NamespacedKeys;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Versioned JSON serializer ({@code schemaVersion = 1}) for PandaCore items. */
public final class ItemSerializer {
    private static final String FIELD_SCHEMA_VERSION = "schemaVersion";
    private static final String FIELD_MATERIAL = "material";
    private static final String FIELD_AMOUNT = "amount";
    private static final String FIELD_TYPE = "type";
    private static final String FIELD_INSTANCE_ID = "instanceId";
    private static final String FIELD_MODEL_ID = "modelId";
    private static final String FIELD_DISPLAY_NAME = "displayName";
    private static final String FIELD_LORE = "lore";
    private static final String FIELD_UNBREAKABLE = "unbreakable";
    private static final String FIELD_GLINT = "enchantmentGlintOverride";
    private static final String FIELD_BUKKIT_YAML = "bukkitYaml";

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final ItemIdentityStore identityStore;
    private final ItemModelBinder modelBinder;

    public ItemSerializer(ItemIdentityStore identityStore, ItemModelBinder modelBinder) {
        this.identityStore = Objects.requireNonNull(identityStore, "identityStore");
        this.modelBinder = Objects.requireNonNull(modelBinder, "modelBinder");
    }

    @SuppressWarnings("deprecation") // Shared by the pinned Paper and Spigot Material APIs.
    public String serialize(ItemStack item) {
        Objects.requireNonNull(item, "item");
        Material material = item.getType();
        if (material.isLegacy() || !material.isItem() || material.isAir()) {
            throw invalid(FIELD_MATERIAL, "cannot serialize non-item material " + material);
        }
        if (item.getAmount() < 1) {
            throw invalid(FIELD_AMOUNT, "amount must be at least 1, got " + item.getAmount());
        }

        Optional<ItemIdentity> identity = identityStore.read(item);
        Optional<NamespacedKey> modelId = modelBinder.read(item);
        modelId.ifPresent(key -> AssetKeys.requireSafe(key, FIELD_MODEL_ID));

        JsonObject root = new JsonObject();
        root.addProperty(FIELD_SCHEMA_VERSION, ItemService.SERIALIZATION_SCHEMA_VERSION);
        root.addProperty(FIELD_MATERIAL, material.getKey().toString());
        root.addProperty(FIELD_AMOUNT, item.getAmount());

        if (identity.isPresent()) {
            ItemIdentity id = identity.get();
            root.addProperty(FIELD_TYPE, id.type().toString());
            id.instanceId().ifPresent(uuid -> root.addProperty(FIELD_INSTANCE_ID, uuid.toString()));
        }
        modelId.ifPresent(key -> root.addProperty(FIELD_MODEL_ID, key.toString()));

        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (meta.hasDisplayName()) {
                    root.addProperty(FIELD_DISPLAY_NAME, meta.getDisplayName());
                }
                if (meta.hasLore()) {
                    List<String> lore = meta.getLore();
                    if (lore != null) {
                        JsonArray loreArray = new JsonArray();
                        for (String line : lore) {
                            loreArray.add(line);
                        }
                        root.add(FIELD_LORE, loreArray);
                    }
                }
                if (meta.isUnbreakable()) {
                    root.addProperty(FIELD_UNBREAKABLE, true);
                }
                if (meta.hasEnchantmentGlintOverride()) {
                    root.addProperty(FIELD_GLINT, meta.getEnchantmentGlintOverride());
                }
            }
        }

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("item", item.clone());
        root.addProperty(FIELD_BUKKIT_YAML, yaml.saveToString());
        return GSON.toJson(root);
    }

    public ItemStack deserialize(String serialized) {
        if (serialized == null || serialized.isBlank()) {
            throw invalid("serialized", "must not be null or blank");
        }
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(serialized);
        } catch (JsonParseException failure) {
            throw invalid("serialized", "malformed JSON: " + failure.getMessage());
        }
        if (!parsed.isJsonObject()) {
            throw invalid("serialized", "expected a JSON object");
        }
        JsonObject root = parsed.getAsJsonObject();

        int schemaVersion = requireInt(root, FIELD_SCHEMA_VERSION);
        if (schemaVersion != ItemService.SERIALIZATION_SCHEMA_VERSION) {
            throw invalid(FIELD_SCHEMA_VERSION, "unsupported version " + schemaVersion);
        }

        Material material = parseMaterial(requireString(root, FIELD_MATERIAL));
        int amount = requireInt(root, FIELD_AMOUNT);
        if (amount < 1) {
            throw invalid(FIELD_AMOUNT, "must be at least 1, got " + amount);
        }

        NamespacedKey type = parseOptionalKey(root, FIELD_TYPE);
        UUID instanceId = parseOptionalUuid(root, FIELD_INSTANCE_ID);
        if (instanceId != null && type == null) {
            throw invalid(FIELD_INSTANCE_ID, "requires '" + FIELD_TYPE + "' to be present");
        }
        NamespacedKey modelId = parseOptionalKey(root, FIELD_MODEL_ID);
        String displayName = optionalString(root, FIELD_DISPLAY_NAME);
        List<String> lore = optionalStringList(root, FIELD_LORE);
        Boolean unbreakable = optionalBoolean(root, FIELD_UNBREAKABLE);
        Boolean glint = optionalBoolean(root, FIELD_GLINT);
        String bukkitYaml = optionalString(root, FIELD_BUKKIT_YAML);

        ItemStack stack = restoreBaseStack(material, amount, bukkitYaml);
        if (type == null && identityStore.read(stack).isPresent()) {
            throw invalid(FIELD_TYPE, "serialized Bukkit metadata contains item identity without top-level 'type'");
        }

        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            throw invalid(FIELD_MATERIAL, "material does not support item metadata: " + material);
        }
        if (displayName != null) {
            meta.setDisplayName(displayName);
        }
        if (lore != null) {
            meta.setLore(lore);
        }
        if (unbreakable != null) {
            meta.setUnbreakable(unbreakable);
        }
        if (glint != null) {
            meta.setEnchantmentGlintOverride(glint);
        }
        if (!stack.setItemMeta(meta)) {
            throw invalid(FIELD_MATERIAL, "cannot apply metadata to " + material);
        }

        modelBinder.bind(stack, modelId);
        if (type != null) {
            identityStore.write(stack, new ItemIdentity(type, Optional.ofNullable(instanceId)));
        }
        return stack;
    }

    private ItemStack restoreBaseStack(Material expectedMaterial, int amount, String bukkitYaml) {
        if (bukkitYaml == null) {
            return new ItemStack(expectedMaterial, amount);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(bukkitYaml);
        } catch (InvalidConfigurationException | RuntimeException failure) {
            throw invalid(FIELD_BUKKIT_YAML, "malformed YAML item payload: " + failure.getMessage());
        }
        Object raw = yaml.get("item");
        if (!(raw instanceof ItemStack restored)) {
            throw invalid(FIELD_BUKKIT_YAML, "missing or non-ItemStack 'item' entry");
        }
        if (restored.getType() != expectedMaterial) {
            throw invalid(FIELD_BUKKIT_YAML, "material mismatch: expected " + expectedMaterial
                    + ", found " + restored.getType());
        }
        ItemStack copy = restored.clone();
        copy.setAmount(amount);
        return copy;
    }

    @SuppressWarnings("deprecation") // Shared by the pinned Paper and Spigot Material APIs.
    private static Material parseMaterial(String raw) {
        NamespacedKey key;
        try {
            key = NamespacedKeys.parse(raw);
        } catch (IllegalArgumentException failure) {
            throw invalid(FIELD_MATERIAL, failure.getMessage());
        }
        Material material = Material.matchMaterial(key.toString());
        if (material == null || material.isLegacy() || !material.isItem() || material.isAir()) {
            throw invalid(FIELD_MATERIAL, "unknown or non-item material '" + raw + "'");
        }
        return material;
    }

    private static int requireInt(JsonObject root, String field) {
        JsonElement element = root.get(field);
        if (element == null || element.isJsonNull()) {
            throw invalid(field, "missing required integer");
        }
        if (!element.isJsonPrimitive()) {
            throw invalid(field, "expected an integer");
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isNumber()) {
            throw invalid(field, "expected an integer");
        }
        try {
            BigDecimal number = primitive.getAsBigDecimal();
            return number.intValueExact();
        } catch (NumberFormatException | ArithmeticException failure) {
            throw invalid(field, "expected an integer");
        }
    }

    private static String requireString(JsonObject root, String field) {
        String value = optionalString(root, field);
        if (value == null) {
            throw invalid(field, "missing required string");
        }
        return value;
    }

    private static String optionalString(JsonObject root, String field) {
        if (!root.has(field) || root.get(field).isJsonNull()) {
            return null;
        }
        JsonElement element = root.get(field);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw invalid(field, "expected a string");
        }
        return element.getAsString();
    }

    private static Boolean optionalBoolean(JsonObject root, String field) {
        if (!root.has(field) || root.get(field).isJsonNull()) {
            return null;
        }
        JsonElement element = root.get(field);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
            throw invalid(field, "expected a boolean");
        }
        return element.getAsBoolean();
    }

    private static List<String> optionalStringList(JsonObject root, String field) {
        if (!root.has(field) || root.get(field).isJsonNull()) {
            return null;
        }
        JsonElement element = root.get(field);
        if (!element.isJsonArray()) {
            throw invalid(field, "expected a JSON array of strings");
        }
        JsonArray array = element.getAsJsonArray();
        List<String> values = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            JsonElement item = array.get(i);
            if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) {
                throw invalid(field, "element at index " + i + " must be a string");
            }
            values.add(item.getAsString());
        }
        return values;
    }

    private static NamespacedKey parseOptionalKey(JsonObject root, String field) {
        String raw = optionalString(root, field);
        if (raw == null) {
            return null;
        }
        try {
            return AssetKeys.requireSafe(NamespacedKeys.parse(raw), field);
        } catch (IllegalArgumentException failure) {
            throw invalid(field, failure.getMessage());
        }
    }

    private static UUID parseOptionalUuid(JsonObject root, String field) {
        String raw = optionalString(root, field);
        if (raw == null) {
            return null;
        }
        try {
            UUID parsed = UUID.fromString(raw);
            if (parsed.toString().equalsIgnoreCase(raw)) {
                return parsed;
            }
        } catch (IllegalArgumentException ignored) {
            // Fall through to unified field error.
        }
        throw invalid(field, "expected a UUID, found '" + raw + "'");
    }

    private static IllegalArgumentException invalid(String field, String detail) {
        return new IllegalArgumentException("Invalid serialized item field '" + field + "': " + detail);
    }
}
