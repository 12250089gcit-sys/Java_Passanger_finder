package com.taxifinder.model;

public final class Passenger {
    private final String id, name, phoneOrEmail;
    public Passenger(String id, String name, String phoneOrEmail) {
        this.id = required(id, "id"); this.name = required(name, "name");
        this.phoneOrEmail = required(phoneOrEmail, "phone/email");
    }
    private static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.trim();
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getPhoneOrEmail() { return phoneOrEmail; }
    @Override public String toString() { return name + " (" + id + ")"; }
}
