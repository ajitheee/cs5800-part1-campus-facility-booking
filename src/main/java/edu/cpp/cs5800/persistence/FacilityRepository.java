package edu.cpp.cs5800.persistence;
import edu.cpp.cs5800.domain.Facility; import java.util.*;
public interface FacilityRepository { Optional<Facility> findById(String id); List<Facility> findAll(); void save(Facility f); }
