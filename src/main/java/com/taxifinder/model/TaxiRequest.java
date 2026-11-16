package com.taxifinder.model;

import java.time.LocalDate;
import java.time.LocalTime;

public final class TaxiRequest {
    public enum Status { WAITING, MATCHED, CANCELLED, GROUPED }

    private final String id;
    private final Passenger passenger;
    private final String pickup, destination;
    private final LocalDate travelDate;
    private final LocalTime departureTime;
    private final int seatsRequired;
    private Status status = Status.WAITING;

    public TaxiRequest(String id, Passenger passenger, String pickup, String destination,
                       LocalDate travelDate, LocalTime departureTime, int seatsRequired) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Request id is required");
        if (passenger == null) throw new IllegalArgumentException("Passenger is required");
        if (pickup == null || pickup.isBlank() || destination == null || destination.isBlank())
            throw new IllegalArgumentException("Pickup and destination are required");
        if (travelDate == null || departureTime == null) throw new IllegalArgumentException("Date and time are required");
        if (seatsRequired < 1) throw new IllegalArgumentException("At least one seat is required");
        this.id = id.trim(); this.passenger = passenger; this.pickup = pickup.trim();
        this.destination = destination.trim(); this.travelDate = travelDate;
        this.departureTime = departureTime; this.seatsRequired = seatsRequired;
    }
    public String getId() { return id; }
    public Passenger getPassenger() { return passenger; }
    public String getPickup() { return pickup; }
    public String getDestination() { return destination; }
    public LocalDate getTravelDate() { return travelDate; }
    public LocalTime getDepartureTime() { return departureTime; }
    public int getSeatsRequired() { return seatsRequired; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) {
        if (status == null) throw new IllegalArgumentException("Status is required");
        this.status = status;
    }
    public String normalizedPickup() { return pickup.trim().toLowerCase(java.util.Locale.ROOT); }
    public String normalizedDestination() { return destination.trim().toLowerCase(java.util.Locale.ROOT); }
    @Override public String toString() {
        return id + " | " + passenger.getName() + " | " + pickup + " -> " + destination +
               " | " + travelDate + " " + departureTime + " | seats=" + seatsRequired + " | " + status;
    }
}
