package edu.cpp.cs5800.domain;

public record Facility(String id, String name, String type, int capacity) {
    public Facility {
        if (id == null || id.isBlank() || name == null || name.isBlank() || capacity <= 0) throw new IllegalArgumentException("Invalid facility");
    }
}
