package dev.pandadevx.core.runtime.minecraft;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinecraftVersionAdaptersTest {
    @Test
    void acceptsOnlyTheClientAndServerPairConfiguredByTheCodec() {
        MinecraftVersionAdapters adapters = new MinecraftVersionAdapters(ServerVersion.V_1_21_11);

        assertEquals(ClientVersion.V_1_21_11, adapters.displayMetadata().clientVersion());
        assertEquals("1.21.11", adapters.resourcePackLayout().minecraftVersion());
        assertEquals("1.21.11", adapters.itemModelBinder().minecraftVersion());
        assertTrue(adapters.acceptsPacket(ServerVersion.V_1_21_11, ClientVersion.V_1_21_11));
        assertFalse(adapters.acceptsPacket(ServerVersion.V_1_21_10, ClientVersion.V_1_21_11));
        assertFalse(adapters.acceptsPacket(ServerVersion.V_1_21_11, ClientVersion.V_1_21_9));
    }

    @Test
    void unsupportedServersHaveNoDisplayAdapters() {
        MinecraftVersionAdapters adapters = new MinecraftVersionAdapters(ServerVersion.V_1_21_10);

        assertFalse(adapters.acceptsClient(ClientVersion.V_1_21_11));
        assertThrows(IllegalStateException.class, adapters::displayMetadata);
        assertThrows(IllegalStateException.class, adapters::attachmentGeometry);
        assertThrows(IllegalStateException.class, adapters::resourcePackLayout);
        assertThrows(IllegalStateException.class, adapters::itemModelBinder);
    }
}
