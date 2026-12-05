package dev.pandadevx.core.runtime.packet;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import java.util.List;

/** Version-specific ItemDisplay metadata behind the internal PacketEvents transport. */
public interface DisplayMetadataCodec {
    ClientVersion clientVersion();

    /** A partial update can omit the appearance or the transform. */
    List<EntityData<?>> encode(DisplayUpdate update, DisplayTransform transform, boolean interpolateTransform);

    /** Returns the item and scale fields present in the packet, or null if neither is present. */
    DisplayUpdate decode(List<EntityData<?>> metadata);

    List<EntityData<?>> replace(List<EntityData<?>> metadata, DisplayUpdate before, DisplayUpdate after);
}
