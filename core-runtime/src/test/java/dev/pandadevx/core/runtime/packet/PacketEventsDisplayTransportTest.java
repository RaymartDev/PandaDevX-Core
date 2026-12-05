package dev.pandadevx.core.runtime.packet;

import dev.pandadevx.core.runtime.packet.PacketEventsDisplayTransport.Passengers;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PacketEventsDisplayTransportTest {
    @Test
    void canBeConstructedBeforePacketEventsStarts() {
        assertNotNull(new PacketEventsDisplayTransport());
    }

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

    @Test
    void preservesTheLatestRealPassengerOrderWhenOneOwnerRemovesItsDisplay() {
        Passengers passengers = new Passengers(new int[] {11, 12});
        passengers.displays.add(41);
        passengers.displays.add(42);
        assertArrayEquals(new int[] {11, 12, 41, 42}, passengers.withDisplays());
        passengers.setReal(new int[] {13, 41, 11});
        assertArrayEquals(new int[] {13, 11, 41, 42}, passengers.withDisplays());
        passengers.displays.remove(41);
        assertArrayEquals(new int[] {13, 11, 42}, passengers.withDisplays());
        passengers.displays.remove(42);
        assertArrayEquals(new int[] {13, 11}, passengers.withDisplays());
    }
}
