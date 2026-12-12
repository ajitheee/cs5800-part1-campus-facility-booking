package edu.cpp.cs5800.policy;

import edu.cpp.cs5800.domain.Booking;
import edu.cpp.cs5800.domain.BookingStatus;

import java.time.Duration;
import java.util.List;

public final class DailyBookingLimit {
    private static final String LIBRARY_STUDY_ROOM_ID = "LIB-101";
    private static final Duration MAX_DAILY_TIME = Duration.ofHours(3);

    private DailyBookingLimit() {}

    public static void ensureWithinLimit(Booking requested, List<Booking> existing) {
        if (!LIBRARY_STUDY_ROOM_ID.equals(requested.facilityId())) {
            return;
        }
        var day = requested.start().toLocalDate();
        var student = requested.userId().strip();
        Duration total = duration(requested);
        for (Booking booking : existing) {
            if (LIBRARY_STUDY_ROOM_ID.equals(booking.facilityId())
                    && booking.status() == BookingStatus.CONFIRMED
                    && booking.start().toLocalDate().equals(day)
                    && booking.userId().strip().equalsIgnoreCase(student)) {
                total = total.plus(duration(booking));
            }
        }
        if (total.compareTo(MAX_DAILY_TIME) > 0) {
            throw new IllegalStateException(
                    "Students can reserve the Library Study Room for up to 3 hours per day.");
        }
    }

    private static Duration duration(Booking booking) {
        return Duration.between(booking.start(), booking.end());
    }
}
