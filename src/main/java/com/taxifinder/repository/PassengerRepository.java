package com.taxifinder.repository;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.dsa.HashTable;
import com.taxifinder.model.Passenger;

public final class PassengerRepository {
    private final DynamicArray<Passenger> all = new DynamicArray<>();
    private final HashTable<String, Passenger> byId = new HashTable<>();

    public void save(Passenger passenger) {
        if (passenger == null) throw new IllegalArgumentException("Passenger is required");
        if (byId.containsKey(passenger.getId())) throw new IllegalArgumentException("Duplicate passenger id: " + passenger.getId());
        all.add(passenger); byId.put(passenger.getId(), passenger);
    }
    public Passenger findById(String id) { return byId.get(id); }
    public DynamicArray<Passenger> findAll() {
        DynamicArray<Passenger> copy = new DynamicArray<>();
        for (int i = 0; i < all.size(); i++) copy.add(all.get(i));
        return copy;
    }
}
