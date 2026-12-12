package edu.cpp.cs5800.command;

import edu.cpp.cs5800.domain.Booking;
import edu.cpp.cs5800.events.BookingEvent;
import edu.cpp.cs5800.events.BookingEventPublisher;
import edu.cpp.cs5800.persistence.BookingRepository;
import edu.cpp.cs5800.persistence.FacilityRepository;
import edu.cpp.cs5800.policy.AvailabilityStrategy;
import edu.cpp.cs5800.policy.DailyBookingLimit;

import java.util.NoSuchElementException;

public record CreateBookingCommand(BookingRepository bookings, FacilityRepository facilities,
                                   AvailabilityStrategy policy, BookingEventPublisher events,
                                   Booking booking) implements BookingCommand<Booking> {
    @Override
    public Booking execute() {
        var facility = facilities.findById(booking.facilityId())
                .orElseThrow(() -> new NoSuchElementException("Facility not found"));
        var existing = bookings.findAll();
        policy.ensureAvailable(facility, existing, booking.start(), booking.end());
        DailyBookingLimit.ensureWithinLimit(booking, existing);
        bookings.save(booking);
        events.publish(new BookingEvent("CREATED", booking));
        return booking;
    }
}
