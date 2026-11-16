package com.taxifinder.algorithms;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.model.TaxiRequest;

public final class SearchingAlgorithms {
    private SearchingAlgorithms() {}

    public static TaxiRequest linearSearchById(DynamicArray<TaxiRequest> requests, String id) {
        for (int i = 0; i < requests.size(); i++)
            if (requests.get(i).getId().equals(id)) return requests.get(i);
        return null;
    }

    public static DynamicArray<TaxiRequest> searchByDestination(DynamicArray<TaxiRequest> requests, String destination) {
        DynamicArray<TaxiRequest> results = new DynamicArray<>();
        if (destination == null) return results;
        for (int i = 0; i < requests.size(); i++) {
            TaxiRequest request = requests.get(i);
            if (request.getStatus() != TaxiRequest.Status.CANCELLED &&
                request.normalizedDestination().equals(destination.trim().toLowerCase(java.util.Locale.ROOT))) {
                results.add(request);
            }
        }
        return results;
    }
}
