package edu.cpp.cs5800.persistence;
import edu.cpp.cs5800.domain.Booking; import java.util.*;
public interface BookingRepository { Optional<Booking> findById(String id); List<Booking> findAll(); void save(Booking b); }
