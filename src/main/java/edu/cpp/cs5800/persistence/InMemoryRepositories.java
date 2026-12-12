package edu.cpp.cs5800.persistence;
import edu.cpp.cs5800.domain.*; import java.util.*; import java.util.concurrent.ConcurrentHashMap;
public final class InMemoryRepositories {
 public static final class Facilities implements FacilityRepository { private final Map<String,Facility> data=new ConcurrentHashMap<>(); public Optional<Facility> findById(String id){return Optional.ofNullable(data.get(id));} public List<Facility> findAll(){return data.values().stream().sorted(Comparator.comparing(Facility::id)).toList();} public void save(Facility f){data.put(f.id(),f);} }
 public static final class Bookings implements BookingRepository { private final Map<String,Booking> data=new ConcurrentHashMap<>(); public Optional<Booking> findById(String id){return Optional.ofNullable(data.get(id));} public List<Booking> findAll(){return data.values().stream().sorted(Comparator.comparing(Booking::start)).toList();} public void save(Booking b){data.put(b.id(),b);} }
}
