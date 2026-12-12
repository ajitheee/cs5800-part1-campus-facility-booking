package edu.cpp.cs5800.notification;
import edu.cpp.cs5800.domain.Booking; import edu.cpp.cs5800.events.*; import java.util.*;
public final class EmailNotificationAdapter implements NotificationPort, BookingObserver { private final List<String> sent=new ArrayList<>(); public void notify(String a,Booking b){sent.add(a+" notification sent to "+b.userId());} public void onBookingEvent(BookingEvent e){notify(e.action(),e.booking());} public List<String> sent(){return List.copyOf(sent);} }
