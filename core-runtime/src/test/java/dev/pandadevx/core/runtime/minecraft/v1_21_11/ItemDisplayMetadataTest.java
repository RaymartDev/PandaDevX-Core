package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.injector.ChannelInjector;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.NettyManager;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import dev.pandadevx.core.runtime.packet.DisplayUpdate;
import dev.pandadevx.core.runtime.packet.DisplayUpdate.Scale;
import io.github.retrooper.packetevents.impl.netty.NettyManagerImpl;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ItemDisplayMetadataTest {
    private static PacketEventsAPI<?> previousApi;
    private final ItemDisplayMetadata codec = new ItemDisplayMetadata();

    @BeforeAll
    static void initPacketEventsSettings() {
        previousApi = PacketEvents.getAPI();
        if (previousApi == null) {
            PacketEvents.setAPI(new StubPacketEventsApi());
        }
    }

    @AfterAll
    static void restorePacketEventsApi() {
        PacketEvents.setAPI(previousApi);
    }

    @Test
    void targetsMinecraft12111ClientProtocol() {
        assertEquals(ClientVersion.V_1_21_11, codec.clientVersion());
    }

    @Test
    void rejectsReplacementWhenInterceptedFieldsDoNotMatch() {
        DisplayUpdate itemOnly = new DisplayUpdate("minecraft:golden_axe", null);
        DisplayUpdate scaleOnly = new DisplayUpdate(null, new Scale(0.5f, 0.5f, 0.5f));

        assertThrows(IllegalArgumentException.class, () -> codec.replace(List.of(), itemOnly, scaleOnly));
    }

    @Test
    void encodesAndDecodesCustomItemModelComponent() {
        DisplayUpdate update = new DisplayUpdate(
                "minecraft:leather_chestplate",
                "example:backpack/traveler",
                new Scale(0.7f, 0.7f, 0.7f));

        List<EntityData<?>> encoded = codec.encode(update, null, false);
        DisplayUpdate decoded = codec.decode(encoded);

        assertEquals(update, decoded);
    }

    @Test
    void encodesVanillaFallbackWithoutItemModelComponent() {
        DisplayUpdate update = new DisplayUpdate(
                "minecraft:leather_chestplate",
                null,
                new Scale(0.7f, 0.7f, 0.7f));

        List<EntityData<?>> encoded = codec.encode(update, null, false);
        DisplayUpdate decoded = codec.decode(encoded);

        assertEquals("minecraft:leather_chestplate", decoded.itemKey());
        assertNull(decoded.itemModelKey());
        assertEquals(update.scale(), decoded.scale());
    }

    @Test
    void replacesCustomModelKeyOnInterceptedMetadata() {
        DisplayUpdate before = new DisplayUpdate(
                "minecraft:leather_chestplate",
                "example:backpack/traveler",
                new Scale(0.5f, 0.5f, 0.5f));
        DisplayUpdate after = new DisplayUpdate(
                "minecraft:leather_chestplate",
                null,
                new Scale(0.5f, 0.5f, 0.5f));

        List<EntityData<?>> encoded = codec.encode(before, null, false);
        List<EntityData<?>> replaced = codec.replace(encoded, before, after);
        DisplayUpdate decoded = codec.decode(replaced);

        assertEquals(after, decoded);
    }

    private static final class StubPacketEventsApi extends PacketEventsAPI<Void> {
        private final NettyManager nettyManager = new NettyManagerImpl();
        private final ServerManager serverManager = (ServerManager) Proxy.newProxyInstance(
                ServerManager.class.getClassLoader(),
                new Class<?>[] {ServerManager.class},
                (proxy, method, args) -> "getVersion".equals(method.getName()) ? ServerVersion.V_1_21_11 : null);

        @Override
        public void load() { }

        @Override
        public boolean isLoaded() {
            return true;
        }

        @Override
        public void init() { }

        @Override
        public boolean isInitialized() {
            return true;
        }

        @Override
        public void terminate() { }

        @Override
        public boolean isTerminated() {
            return false;
        }

        @Override
        public Void getPlugin() {
            return null;
        }

        @Override
        public ServerManager getServerManager() {
            return serverManager;
        }

        @Override
        public ProtocolManager getProtocolManager() {
            return null;
        }

        @Override
        public PlayerManager getPlayerManager() {
            return null;
        }

        @Override
        public NettyManager getNettyManager() {
            return nettyManager;
        }

        @Override
        public ChannelInjector getInjector() {
            return null;
        }
    }
}
