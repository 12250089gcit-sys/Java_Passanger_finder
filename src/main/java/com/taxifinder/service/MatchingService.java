package com.taxifinder.service;

import com.taxifinder.algorithms.PassengerMatchingAlgorithm;
import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.model.MatchResult;
import com.taxifinder.model.TaxiRequest;

public final class MatchingService {
    private final RequestService requestService;
    private final PassengerMatchingAlgorithm algorithm;
    public MatchingService(RequestService requestService, long timeToleranceMinutes) {
        this.requestService = requestService;
        this.algorithm = new PassengerMatchingAlgorithm(timeToleranceMinutes);
    }
    public DynamicArray<MatchResult> findMatches(String requestId) {
        TaxiRequest target = requestService.find(requestId);
        if (target == null) throw new IllegalArgumentException("Request not found: " + requestId);
        return algorithm.findMatches(target, requestService.all());
    }
}
