package edu.cpp.cs5800.command;

import edu.cpp.cs5800.domain.Booking;
import edu.cpp.cs5800.events.BookingEvent;
import edu.cpp.cs5800.events.BookingEventPublisher;
import edu.cpp.cs5800.persistence.BookingRepository;

import java.util.NoSuchElementException;

public record CancelBookingCommand(BookingRepository bookings, BookingEventPublisher events,
                                   String id) implements BookingCommand<Booking> {
    @Override
    public Booking execute() {
        Booking cancelled = bookings.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"))
                .cancel();
        bookings.save(cancelled);
        events.publish(new BookingEvent("CANCELLED", cancelled));
        return cancelled;
    }
}
