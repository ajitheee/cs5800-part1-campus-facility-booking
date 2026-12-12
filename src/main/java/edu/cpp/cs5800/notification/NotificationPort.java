package edu.cpp.cs5800.notification;
import edu.cpp.cs5800.domain.Booking;
public interface NotificationPort { void notify(String action, Booking booking); }
