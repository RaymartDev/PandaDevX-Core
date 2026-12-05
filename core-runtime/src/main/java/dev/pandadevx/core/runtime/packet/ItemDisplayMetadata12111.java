package dev.pandadevx.core.runtime.packet;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.util.Vector3f;
import dev.pandadevx.core.runtime.packet.DisplayUpdate.Scale;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** ItemDisplay metadata layout for Minecraft Java 1.21.11. */
final class ItemDisplayMetadata12111 {
    private static final int SCALE = 12;
    private static final int ITEM_STACK = 23;
    static final ClientVersion CLIENT_VERSION = ClientVersion.V_1_21_11;

    private ItemDisplayMetadata12111() { }

    static List<EntityData<?>> encode(DisplayUpdate update) {
        List<EntityData<?>> metadata = new ArrayList<>(2);
        if (update.scale() != null) {
            metadata.add(scale(update.scale()));
        }
        if (update.itemKey() != null) {
            metadata.add(item(update.itemKey()));
        }
        return metadata;
    }

    static DisplayUpdate decode(List<EntityData<?>> metadata) {
        String itemKey = null;
        Scale scale = null;
        for (EntityData<?> entry : metadata) {
            if (isItem(entry)) {
                ItemStack stack = (ItemStack) entry.getValue();
                itemKey = stack.getType().getName().toString();
            } else if (isScale(entry)) {
                Vector3f vector = (Vector3f) entry.getValue();
                scale = new Scale(vector.x, vector.y, vector.z);
            }
        }
        return itemKey == null && scale == null ? null : new DisplayUpdate(itemKey, scale);
    }

    static List<EntityData<?>> replace(List<EntityData<?>> metadata, DisplayUpdate before, DisplayUpdate after) {
        if ((before.itemKey() == null) != (after.itemKey() == null)
                || (before.scale() == null) != (after.scale() == null)) {
            throw new IllegalArgumentException("An intercepted display update can only replace fields it contains");
        }
        boolean changeItem = !Objects.equals(before.itemKey(), after.itemKey());
        boolean changeScale = !Objects.equals(before.scale(), after.scale());
        List<EntityData<?>> result = new ArrayList<>(metadata.size());
        for (EntityData<?> entry : metadata) {
            if (changeItem && isItem(entry)) {
                result.add(item(after.itemKey()));
            } else if (changeScale && isScale(entry)) {
                result.add(scale(after.scale()));
            } else {
                result.add(entry);
            }
        }
        return result;
    }

    private static boolean isScale(EntityData<?> entry) {
        return entry.getIndex() == SCALE && entry.getType() == EntityDataTypes.VECTOR3F;
    }

    private static boolean isItem(EntityData<?> entry) {
        return entry.getIndex() == ITEM_STACK && entry.getType() == EntityDataTypes.ITEMSTACK;
    }

    private static EntityData<Vector3f> scale(Scale scale) {
        return new EntityData<>(SCALE, EntityDataTypes.VECTOR3F, new Vector3f(scale.x(), scale.y(), scale.z()));
    }

    private static EntityData<ItemStack> item(String key) {
        ItemType type = ItemTypes.getByName(key);
        if (type == null || type.getId(CLIENT_VERSION) < 0) {
            throw new IllegalArgumentException("Unknown Minecraft 1.21.11 item key: " + key);
        }
        ItemStack stack = type == ItemTypes.AIR ? ItemStack.EMPTY
                : ItemStack.builder().type(type).amount(1).version(CLIENT_VERSION).build();
        return new EntityData<>(ITEM_STACK, EntityDataTypes.ITEMSTACK, stack);
    }
}
