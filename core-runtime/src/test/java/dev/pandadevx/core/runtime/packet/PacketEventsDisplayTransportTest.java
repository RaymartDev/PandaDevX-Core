package dev.pandadevx.core.runtime.packet;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PacketEventsDisplayTransportTest {
    @Test
    void skipsOccupiedRealAndVirtualIds() {
        AtomicInteger counter = new AtomicInteger(20);
        int id = PacketEventsDisplayTransport.reserveEntityId(counter::incrementAndGet,
                candidate -> candidate == 21 || candidate == 22);

        assertEquals(23, id);
    }

    @Test
    void refusesToOverwriteAnOccupiedIdWhenNoFreeCandidateIsAvailable() {
        assertThrows(IllegalStateException.class,
                () -> PacketEventsDisplayTransport.reserveEntityId(() -> 21, id -> id == 21));
    }
}
