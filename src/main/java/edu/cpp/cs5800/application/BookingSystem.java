package edu.cpp.cs5800.application;

import edu.cpp.cs5800.command.BookingCommand;
import edu.cpp.cs5800.command.CancelBookingCommand;
import edu.cpp.cs5800.command.CreateBookingCommand;
import edu.cpp.cs5800.domain.Booking;
import edu.cpp.cs5800.domain.Facility;
import edu.cpp.cs5800.events.AuditLogObserver;
import edu.cpp.cs5800.events.BookingEventPublisher;
import edu.cpp.cs5800.factory.FacilityFactory;
import edu.cpp.cs5800.notification.EmailNotificationAdapter;
import edu.cpp.cs5800.persistence.BookingRepository;
import edu.cpp.cs5800.persistence.FacilityRepository;
import edu.cpp.cs5800.persistence.InMemoryRepositories;
import edu.cpp.cs5800.policy.AvailabilityStrategy;
import edu.cpp.cs5800.policy.BusinessHoursStrategy;

import java.time.LocalDateTime;
import java.util.List;

public final class BookingSystem {
    private final FacilityRepository facilities = new InMemoryRepositories.Facilities();
    private final BookingRepository bookings = new InMemoryRepositories.Bookings();
    private final BookingEventPublisher events = new BookingEventPublisher();
    private final AvailabilityStrategy policy = new BusinessHoursStrategy();
    private final AuditLogObserver audit = new AuditLogObserver();
    private final EmailNotificationAdapter notifications = new EmailNotificationAdapter();

    private BookingSystem() {
        events.subscribe(audit);
        events.subscribe(notifications);
        facilities.save(FacilityFactory.create("LIB-101", "Library Study Room", "STUDY_ROOM", 8));
        facilities.save(FacilityFactory.create("GYM-201", "Campus Gym Court", "COURT", 30));
        facilities.save(FacilityFactory.create("LAB-301", "Computer Lab", "LAB", 24));
    }

    private static class Holder {
        private static final BookingSystem INSTANCE = new BookingSystem();
    }

    public static BookingSystem getInstance() {
        return Holder.INSTANCE;
    }

    public static BookingSystem inMemory() {
        return new BookingSystem();
    }

    public List<Facility> facilities() { return facilities.findAll(); }

    public synchronized List<Booking> bookings() { return bookings.findAll(); }

    public synchronized List<String> auditEntries() { return audit.entries(); }

    public synchronized List<String> notificationEntries() { return notifications.sent(); }

    public Booking createBooking(String facilityId, String userId, LocalDateTime start,
                                 LocalDateTime end, String purpose) {
        Booking booking = Booking.builder().facilityId(facilityId).userId(userId)
                .start(start).end(end).purpose(purpose).build();
        return execute(new CreateBookingCommand(bookings, facilities, policy, events, booking));
    }

    public Booking cancelBooking(String id) {
        return execute(new CancelBookingCommand(bookings, events, id));
    }

    // Availability check, write and event delivery share the same critical section.
    private synchronized Booking execute(BookingCommand<Booking> command) {
        return command.execute();
    }
}
