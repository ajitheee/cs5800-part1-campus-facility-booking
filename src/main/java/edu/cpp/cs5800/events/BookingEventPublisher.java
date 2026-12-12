package edu.cpp.cs5800.events;
import java.util.*;
public final class BookingEventPublisher { private final List<BookingObserver> observers=new ArrayList<>(); public void subscribe(BookingObserver o){observers.add(o);} public void publish(BookingEvent e){observers.forEach(o->o.onBookingEvent(e));} }
