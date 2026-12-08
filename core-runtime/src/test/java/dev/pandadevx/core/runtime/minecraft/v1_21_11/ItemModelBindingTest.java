package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.api.NamespacedKeys;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemModelBindingTest {
    private final ItemModelBinding binder = new ItemModelBinding();

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void bindsReadsAndClearsMinecraft12111ItemModelComponent() {
        // MockBukkit 4.110.0's ItemMetaMock copy constructor drops itemModel on clone; test ItemModelBinding directly
        // against a stack whose ItemMeta preserves setItemModel/getItemModel across setItemMeta/getItemMeta.
        ModelPreservingItemStack stack = new ModelPreservingItemStack(Material.LEATHER_CHESTPLATE);
        NamespacedKey model = NamespacedKeys.parse("example:backpack/traveler");

        assertEquals("1.21.11", binder.minecraftVersion());
        assertTrue(binder.read(stack).isEmpty());

        binder.bind(stack, model);
        assertEquals(Optional.of(model), binder.read(stack));
        assertEquals(model, stack.getItemMeta().getItemModel());

        binder.bind(stack, null);
        assertTrue(binder.read(stack).isEmpty());
    }

    @Test
    void rejectsBindingOnAirItemStackAndUnsafeKeys() {
        ItemStack air = new ItemStack(Material.AIR);
        NamespacedKey model = NamespacedKeys.parse("example:backpack/traveler");

        assertThrows(IllegalArgumentException.class, () -> binder.bind(air, model));
        ModelPreservingItemStack valid = new ModelPreservingItemStack(Material.STICK);
        NamespacedKey traversal = NamespacedKey.fromString("example:../escape");
        assertThrows(AssetValidationException.class, () -> binder.bind(valid, traversal));
    }

    private static final class ModelPreservingItemStack extends ItemStack {
        private final AtomicReference<NamespacedKey> storedModel = new AtomicReference<>();
        private boolean hasMeta;

        private ModelPreservingItemStack(Material type) {
            super(type);
        }

        @Override
        public boolean hasItemMeta() {
            return hasMeta;
        }

        @Override
        public ItemMeta getItemMeta() {
            return proxyMeta(storedModel.get());
        }

        @Override
        public boolean setItemMeta(ItemMeta meta) {
            hasMeta = meta != null;
            storedModel.set(meta == null ? null : meta.getItemModel());
            return true;
        }

        private static ItemMeta proxyMeta(NamespacedKey initialModel) {
            AtomicReference<NamespacedKey> model = new AtomicReference<>(initialModel);
            return (ItemMeta) Proxy.newProxyInstance(
                    ItemMeta.class.getClassLoader(),
                    new Class<?>[] {ItemMeta.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setItemModel" -> {
                            model.set((NamespacedKey) args[0]);
                            yield null;
                        }
                        case "getItemModel" -> model.get();
                        case "hasItemModel" -> model.get() != null;
                        case "clone" -> proxyMeta(model.get());
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }
    }
}
