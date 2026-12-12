package edu.cpp.cs5800.domain;

import java.time.LocalDateTime;
import java.util.UUID;

public record Booking(String id, String facilityId, String userId, LocalDateTime start,
                      LocalDateTime end, String purpose, BookingStatus status) {
    public Booking {
        if (id == null || id.isBlank() || facilityId == null || facilityId.isBlank()
                || userId == null || userId.isBlank() || purpose == null || purpose.isBlank()
                || start == null || end == null || status == null) {
            throw new IllegalArgumentException("Missing booking field");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("End must be after start");
        }
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String facilityId;
        private String userId;
        private String purpose;
        private LocalDateTime start;
        private LocalDateTime end;

        public Builder facilityId(String value) { facilityId = value; return this; }
        public Builder userId(String value) { userId = value; return this; }
        public Builder purpose(String value) { purpose = value; return this; }
        public Builder start(LocalDateTime value) { start = value; return this; }
        public Builder end(LocalDateTime value) { end = value; return this; }

        public Booking build() {
            return new Booking(UUID.randomUUID().toString(), facilityId, userId, start, end,
                    purpose, BookingStatus.CONFIRMED);
        }
    }

    public Booking cancel() {
        if (status == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking already cancelled");
        }
        return new Booking(id, facilityId, userId, start, end, purpose, BookingStatus.CANCELLED);
    }

    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return status == BookingStatus.CONFIRMED && start.isBefore(otherEnd) && otherStart.isBefore(end);
    }
}
