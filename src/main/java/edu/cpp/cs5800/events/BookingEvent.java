package edu.cpp.cs5800.events;
import edu.cpp.cs5800.domain.Booking;
public record BookingEvent(String action, Booking booking) {}
