package com.taxifinder.service;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.dsa.HashTable;
import com.taxifinder.dsa.Queue;
import com.taxifinder.model.TaxiRequest;
import com.taxifinder.repository.RequestRepository;

public final class RequestService {
    private final RequestRepository repository;
    private final Queue<TaxiRequest> waitingQueue = new Queue<>();
    private final HashTable<String, Boolean> queuedIds = new HashTable<>();

    public RequestService(RequestRepository repository) { this.repository = repository; }

    public void create(TaxiRequest request) {
        repository.save(request);
        enqueueIfNeeded(request);
    }

    public TaxiRequest find(String id) { return repository.findById(id); }
    public DynamicArray<TaxiRequest> all() { return repository.findAll(); }
    public DynamicArray<TaxiRequest> byDestination(String destination) { return repository.findByDestination(destination); }
    public int waitingQueueSize() { return waitingQueue.size(); }

    /** Processes the next request in FIFO order; cancelled requests are skipped. */
    public TaxiRequest nextWaitingRequest() {
        while (!waitingQueue.isEmpty()) {
            TaxiRequest request = waitingQueue.dequeue();
            queuedIds.remove(request.getId());
            if (request.getStatus() == TaxiRequest.Status.WAITING) return request;
        }
        return null;
    }

    /** Returns a request to FIFO processing after it leaves a group. */
    public void returnToWaiting(TaxiRequest request) {
        if (request == null) throw new IllegalArgumentException("Request is required");
        request.setStatus(TaxiRequest.Status.WAITING);
        enqueueIfNeeded(request);
    }

    private void enqueueIfNeeded(TaxiRequest request) {
        if (!queuedIds.containsKey(request.getId())) {
            waitingQueue.enqueue(request);
            queuedIds.put(request.getId(), Boolean.TRUE);
        }
    }

    public boolean cancel(String requestId) {
        TaxiRequest request = repository.findById(requestId);
        if (request == null || request.getStatus() == TaxiRequest.Status.CANCELLED) return false;
        request.setStatus(TaxiRequest.Status.CANCELLED);
        return true;
    }
}
