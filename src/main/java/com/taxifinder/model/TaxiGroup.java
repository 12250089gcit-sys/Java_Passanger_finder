package com.taxifinder.model;

import com.taxifinder.dsa.DynamicArray;

public final class TaxiGroup {
    private final String id;
    private final String pickup, destination;
    private final java.time.LocalDate travelDate;
    private final java.time.LocalTime departureTime;
    private final int capacity;
    private int occupiedSeats;
    private final DynamicArray<TaxiRequest> members = new DynamicArray<>();
    private boolean cancelled;

    public TaxiGroup(String id, TaxiRequest firstMember, int capacity) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Group id is required");
        if (firstMember == null) throw new IllegalArgumentException("First request is required");
        if (capacity < 1 || firstMember.getSeatsRequired() > capacity) throw new IllegalArgumentException("Invalid capacity");
        this.id = id.trim(); this.pickup = firstMember.getPickup(); this.destination = firstMember.getDestination();
        this.travelDate = firstMember.getTravelDate(); this.departureTime = firstMember.getDepartureTime();
        this.capacity = capacity;
        addMember(firstMember);
    }
    public String getId() { return id; }
    public int getCapacity() { return capacity; }
    public int getOccupiedSeats() { return occupiedSeats; }
    public int getAvailableSeats() { return capacity - occupiedSeats; }
    public boolean isCancelled() { return cancelled; }
    public int getMemberCount() { return members.size(); }
    public TaxiRequest getMember(int index) { return members.get(index); }

    public boolean canJoin(TaxiRequest request, long toleranceMinutes) {
        if (cancelled || request == null || request.getStatus() == TaxiRequest.Status.CANCELLED) return false;
        if (request.getSeatsRequired() > getAvailableSeats()) return false;
        if (!pickup.trim().equalsIgnoreCase(request.getPickup().trim())) return false;
        if (!destination.trim().equalsIgnoreCase(request.getDestination().trim())) return false;
        if (!travelDate.equals(request.getTravelDate())) return false;
        long delta = Math.abs(java.time.Duration.between(departureTime, request.getDepartureTime()).toMinutes());
        return delta <= toleranceMinutes;
    }
    public void addMember(TaxiRequest request) {
        if (request == null || request.getStatus() != TaxiRequest.Status.WAITING)
            throw new IllegalStateException("Only waiting requests can join a group");
        if (!pickup.equalsIgnoreCase(request.getPickup()) || !destination.equalsIgnoreCase(request.getDestination())
                || !travelDate.equals(request.getTravelDate()))
            throw new IllegalArgumentException("Request route and date must match the group");
        if (request.getSeatsRequired() > getAvailableSeats()) throw new IllegalStateException("Not enough seats");
        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).getId().equals(request.getId())) throw new IllegalStateException("Request already in group");
            if (members.get(i).getPassenger().getId().equals(request.getPassenger().getId()))
                throw new IllegalStateException("Passenger already belongs to this group");
        }
        members.add(request); occupiedSeats += request.getSeatsRequired();
        request.setStatus(TaxiRequest.Status.GROUPED);
    }
    public boolean removeMember(String requestId) {
        for (int i = 0; i < members.size(); i++) {
            TaxiRequest request = members.get(i);
            if (request.getId().equals(requestId)) {
                members.removeAt(i); occupiedSeats -= request.getSeatsRequired();
                if (request.getStatus() != TaxiRequest.Status.CANCELLED) request.setStatus(TaxiRequest.Status.WAITING);
                return true;
            }
        }
        return false;
    }
    public void cancel() {
        cancelled = true;
        for (int i = 0; i < members.size(); i++) members.get(i).setStatus(TaxiRequest.Status.CANCELLED);
        members.clear(); occupiedSeats = 0;
    }
    @Override public String toString() {
        return id + " | " + pickup + " -> " + destination + " | seats " + occupiedSeats + "/" + capacity +
               " | members=" + members.size() + (cancelled ? " | CANCELLED" : "");
    }
}
