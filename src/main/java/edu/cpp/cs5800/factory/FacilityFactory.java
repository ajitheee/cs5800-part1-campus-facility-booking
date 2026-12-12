package edu.cpp.cs5800.factory;

import edu.cpp.cs5800.domain.Facility;

import java.util.Locale;

public final class FacilityFactory {
    private FacilityFactory() {}

    public static Facility create(String id, String name, String type, int capacity) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Facility type required");
        }
        return new Facility(id, name, type.toUpperCase(Locale.ROOT), capacity);
    }
}
