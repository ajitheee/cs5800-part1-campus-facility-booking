package edu.cpp.cs5800.policy;
import edu.cpp.cs5800.domain.*; import java.time.*; import java.util.*;
public interface AvailabilityStrategy { void ensureAvailable(Facility f, List<Booking> existing, LocalDateTime start, LocalDateTime end); }
