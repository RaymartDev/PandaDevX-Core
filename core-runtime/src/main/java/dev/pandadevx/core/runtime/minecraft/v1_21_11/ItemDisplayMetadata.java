package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemModel;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3f;
import dev.pandadevx.core.runtime.packet.DisplayMetadataCodec;
import dev.pandadevx.core.runtime.packet.DisplayTransform;
import dev.pandadevx.core.runtime.packet.DisplayUpdate;
import dev.pandadevx.core.runtime.packet.DisplayUpdate.Scale;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.joml.Quaternionf;

/** ItemDisplay metadata layout for Minecraft Java 1.21.11. */
public final class ItemDisplayMetadata implements DisplayMetadataCodec {
    private static final int INTERPOLATION_DELAY = 8;
    private static final int INTERPOLATION_DURATION = 9;
    private static final int TRANSLATION = 11;
    private static final int SCALE = 12;
    private static final int LEFT_ROTATION = 13;
    private static final int ITEM_STACK = 23;
    private static final ClientVersion CLIENT_VERSION = ClientVersion.V_1_21_11;

    @Override
    public ClientVersion clientVersion() {
        return CLIENT_VERSION;
    }

    @Override
    public List<EntityData<?>> encode(DisplayUpdate update, DisplayTransform transform, boolean interpolateTransform) {
        List<EntityData<?>> metadata = new ArrayList<>(6);
        if (transform != null) {
            if (interpolateTransform) {
                metadata.add(new EntityData<>(INTERPOLATION_DELAY, EntityDataTypes.INT, 0));
                metadata.add(new EntityData<>(INTERPOLATION_DURATION, EntityDataTypes.INT, 1));
            }
            metadata.add(new EntityData<>(TRANSLATION, EntityDataTypes.VECTOR3F,
                    new Vector3f(transform.x(), transform.y(), transform.z())));
            Quaternionf rotation = new Quaternionf().rotationYXZ((float) Math.toRadians(-transform.yaw()),
                    (float) Math.toRadians(transform.pitch()), 0);
            metadata.add(new EntityData<>(LEFT_ROTATION, EntityDataTypes.QUATERNION,
                    new Quaternion4f(rotation.x, rotation.y, rotation.z, rotation.w)));
        }
        if (update != null) {
            if (update.scale() != null) {
                metadata.add(scale(update.scale()));
            }
            if (update.itemKey() != null) {
                metadata.add(item(update.itemKey(), update.itemModelKey()));
            }
        }
        return metadata;
    }

    @Override
    public DisplayUpdate decode(List<EntityData<?>> metadata) {
        String itemKey = null;
        String itemModelKey = null;
        Scale scale = null;
        for (EntityData<?> entry : metadata) {
            if (isItem(entry)) {
                ItemStack stack = (ItemStack) entry.getValue();
                itemKey = stack.getType().getName().toString();
                Optional<?> patched = stack.getComponents().getPatches().get(ComponentTypes.ITEM_MODEL);
                if (patched != null && patched.isPresent() && patched.get() instanceof ItemModel model) {
                    itemModelKey = model.getModelLocation().toString();
                } else {
                    itemModelKey = null;
                }
            } else if (isScale(entry)) {
                Vector3f vector = (Vector3f) entry.getValue();
                scale = new Scale(vector.x, vector.y, vector.z);
            }
        }
        return itemKey == null && scale == null ? null : new DisplayUpdate(itemKey, itemModelKey, scale);
    }

    @Override
    public List<EntityData<?>> replace(List<EntityData<?>> metadata, DisplayUpdate before, DisplayUpdate after) {
        if ((before.itemKey() == null) != (after.itemKey() == null)
                || (before.scale() == null) != (after.scale() == null)) {
            throw new IllegalArgumentException("An intercepted display update can only replace fields it contains");
        }
        boolean changeItem = !Objects.equals(before.itemKey(), after.itemKey())
                || !Objects.equals(before.itemModelKey(), after.itemModelKey());
        boolean changeScale = !Objects.equals(before.scale(), after.scale());
        List<EntityData<?>> result = new ArrayList<>(metadata.size());
        for (EntityData<?> entry : metadata) {
            if (changeItem && isItem(entry)) {
                result.add(item(after.itemKey(), after.itemModelKey()));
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

    private static EntityData<ItemStack> item(String key, String modelKey) {
        ItemType type = ItemTypes.getByName(key);
        if (type == null || type.getId(CLIENT_VERSION) < 0) {
            throw new IllegalArgumentException("Unknown Minecraft " + CLIENT_VERSION.getReleaseName()
                    + " item key: " + key);
        }
        if (type == ItemTypes.AIR) {
            return new EntityData<>(ITEM_STACK, EntityDataTypes.ITEMSTACK, ItemStack.EMPTY);
        }
        ItemStack.Builder builder = ItemStack.builder()
                .type(type)
                .amount(1)
                .version(CLIENT_VERSION);
        if (modelKey != null) {
            builder.component(ComponentTypes.ITEM_MODEL, new ItemModel(new ResourceLocation(modelKey)));
        }
        return new EntityData<>(ITEM_STACK, EntityDataTypes.ITEMSTACK, builder.build());
    }
}
