package edu.cpp.cs5800.events;
import java.util.*;
public final class AuditLogObserver implements BookingObserver { private final List<String> entries=new ArrayList<>(); public void onBookingEvent(BookingEvent e){entries.add(e.action()+":"+e.booking().id());} public List<String> entries(){return List.copyOf(entries);} }
