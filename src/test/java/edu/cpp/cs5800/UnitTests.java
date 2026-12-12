package edu.cpp.cs5800;

import edu.cpp.cs5800.application.BookingSystem;
import edu.cpp.cs5800.domain.Booking;
import edu.cpp.cs5800.domain.BookingStatus;
import edu.cpp.cs5800.factory.FacilityFactory;
import edu.cpp.cs5800.policy.BusinessHoursStrategy;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class UnitTests {
    private static final LocalDateTime START = LocalDateTime.parse("2030-04-10T10:00");
    private static final LocalDateTime END = START.plusHours(1);
    private final BusinessHoursStrategy policy = new BusinessHoursStrategy();
    private final edu.cpp.cs5800.domain.Facility room = FacilityFactory.create("LIB-101", "Library", "study_room", 8);

    @Test
    void factoryNormalizesType() {
        assertEquals("STUDY_ROOM", room.type());
        assertThrows(IllegalArgumentException.class, () -> FacilityFactory.create("X", "Room", " ", 1));
    }

    @Test
    void builderValidatesUserAndInterval() {
        assertThrows(IllegalArgumentException.class,
                () -> Booking.builder().facilityId(room.id()).userId(" ").start(START).end(END).purpose("Study").build());
        assertThrows(IllegalArgumentException.class,
                () -> Booking.builder().facilityId(room.id()).userId("student").start(START).end(START).purpose("Study").build());
    }

    @Test
    void enforcesExactOpeningAndClosingTimes() {
        var open = START.withHour(8);
        var close = START.withHour(22);
        assertDoesNotThrow(() -> policy.ensureAvailable(room, List.of(), open, close));
        assertThrows(IllegalArgumentException.class,
                () -> policy.ensureAvailable(room, List.of(), open.minusMinutes(1), close));
        assertThrows(IllegalArgumentException.class,
                () -> policy.ensureAvailable(room, List.of(), open, close.plusMinutes(1)));
        assertThrows(IllegalArgumentException.class,
                () -> policy.ensureAvailable(room, List.of(), open, close.plusDays(1)));
    }

    @Test
    void rejectsSameRoomOverlapAndAllowsAdjacentReservations() {
        Booking booking = sampleBooking();
        assertThrows(IllegalStateException.class,
                () -> policy.ensureAvailable(room, List.of(booking), START.plusMinutes(30), END.plusMinutes(30)));
        assertDoesNotThrow(() -> policy.ensureAvailable(room, List.of(booking), END, END.plusHours(1)));
        var otherRoom = FacilityFactory.create("LAB-301", "Lab", "LAB", 10);
        assertDoesNotThrow(() -> policy.ensureAvailable(otherRoom, List.of(booking), START, END));
    }

    @Test
    void cancellationPreservesOriginalAndReleasesTimeSlot() {
        Booking original = sampleBooking();
        Booking cancelled = original.cancel();
        assertEquals(original.id(), cancelled.id());
        assertEquals(BookingStatus.CONFIRMED, original.status());
        assertEquals(BookingStatus.CANCELLED, cancelled.status());
        assertThrows(IllegalStateException.class, cancelled::cancel);
        assertDoesNotThrow(() -> policy.ensureAvailable(room, List.of(cancelled), START, END));
    }

    @Test
    void overlappingConcurrentCommandsProduceOneBookingAndOneEvent() throws Exception {
        var system = BookingSystem.inMemory();
        Callable<Boolean> request = () -> {
            try {
                system.createBooking(room.id(), "student", START, END, "Study");
                return true;
            } catch (IllegalStateException conflict) {
                return false;
            }
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var results = executor.invokeAll(List.of(request, request));
            assertNotEquals(results.get(0).get(), results.get(1).get());
        }
        assertEquals(1, system.bookings().size());
        assertEquals(1, system.auditEntries().size());
        assertEquals(1, system.notificationEntries().size());
    }

    private Booking sampleBooking() {
        return Booking.builder().facilityId(room.id()).userId("student")
                .start(START).end(END).purpose("Study").build();
    }
}
