package edu.cpp.cs5800.policy;

import edu.cpp.cs5800.domain.Booking;
import edu.cpp.cs5800.domain.Facility;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class BusinessHoursStrategy implements AvailabilityStrategy {
    private static final LocalTime OPEN = LocalTime.of(8, 0);
    private static final LocalTime CLOSE = LocalTime.of(22, 0);

    @Override
    public void ensureAvailable(Facility facility, List<Booking> existing,
                                LocalDateTime start, LocalDateTime end) {
        if (!start.toLocalDate().equals(end.toLocalDate())
                || start.toLocalTime().isBefore(OPEN) || end.toLocalTime().isAfter(CLOSE)) {
            throw new IllegalArgumentException("Bookings must be same-day and between 08:00 and 22:00");
        }
        if (existing.stream().anyMatch(booking ->
                booking.facilityId().equals(facility.id()) && booking.overlaps(start, end))) {
            throw new IllegalStateException("Facility is already booked for that time");
        }
    }
}
