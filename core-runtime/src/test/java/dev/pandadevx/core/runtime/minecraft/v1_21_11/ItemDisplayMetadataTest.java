package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import dev.pandadevx.core.runtime.packet.DisplayUpdate;
import dev.pandadevx.core.runtime.packet.DisplayUpdate.Scale;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ItemDisplayMetadataTest {
    private final ItemDisplayMetadata codec = new ItemDisplayMetadata();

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
}
