package com.taxifinder.repository;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.dsa.HashTable;
import com.taxifinder.model.TaxiRequest;

public final class RequestRepository {
    private final DynamicArray<TaxiRequest> all = new DynamicArray<>();
    private final HashTable<String, TaxiRequest> byId = new HashTable<>();
    private final HashTable<String, DynamicArray<TaxiRequest>> byDestination = new HashTable<>();

    public void save(TaxiRequest request) {
        if (request == null) throw new IllegalArgumentException("Request is required");
        if (byId.containsKey(request.getId())) throw new IllegalArgumentException("Duplicate request id: " + request.getId());
        all.add(request); byId.put(request.getId(), request);
        String destination = request.normalizedDestination();
        DynamicArray<TaxiRequest> bucket = byDestination.get(destination);
        if (bucket == null) { bucket = new DynamicArray<>(); byDestination.put(destination, bucket); }
        bucket.add(request);
    }
    public TaxiRequest findById(String id) { return byId.get(id); }
    public DynamicArray<TaxiRequest> findAll() {
        DynamicArray<TaxiRequest> copy = new DynamicArray<>();
        for (int i = 0; i < all.size(); i++) copy.add(all.get(i));
        return copy;
    }
    public DynamicArray<TaxiRequest> findByDestination(String destination) {
        DynamicArray<TaxiRequest> source = destination == null ? null :
            byDestination.get(destination.trim().toLowerCase(java.util.Locale.ROOT));
        DynamicArray<TaxiRequest> copy = new DynamicArray<>();
        if (source != null) for (int i = 0; i < source.size(); i++) copy.add(source.get(i));
        return copy;
    }
}
