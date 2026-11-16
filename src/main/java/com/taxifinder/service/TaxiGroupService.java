package com.taxifinder.service;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.model.TaxiGroup;
import com.taxifinder.model.TaxiRequest;
import com.taxifinder.repository.TaxiGroupRepository;

public final class TaxiGroupService {
    private final TaxiGroupRepository groups;
    private final RequestService requests;
    private int nextGroupNumber = 1;

    public TaxiGroupService(TaxiGroupRepository groups, RequestService requests) {
        this.groups = groups; this.requests = requests;
    }

    public TaxiGroup create(String firstRequestId, int capacity) {
        TaxiRequest first = requireWaitingRequest(firstRequestId);
        TaxiGroup group = new TaxiGroup("G" + nextGroupNumber++, first, capacity);
        groups.save(group);
        return group;
    }

    public boolean join(String groupId, String requestId, long toleranceMinutes) {
        TaxiGroup group = groups.findById(groupId);
        if (group == null || group.isCancelled()) throw new IllegalArgumentException("Active group not found: " + groupId);
        TaxiRequest request = requireWaitingRequest(requestId);
        if (!group.canJoin(request, toleranceMinutes)) return false;
        group.addMember(request);
        return true;
    }

    public boolean leave(String groupId, String requestId) {
        TaxiGroup group = groups.findById(groupId);
        if (group == null || group.isCancelled()) return false;
        TaxiRequest request = requests.find(requestId);
        if (request == null || !group.removeMember(requestId)) return false;
        requests.returnToWaiting(request);
        return true;
    }

    public boolean cancelRequest(String requestId) {
        TaxiRequest request = requests.find(requestId);
        if (request == null || request.getStatus() == TaxiRequest.Status.CANCELLED) return false;
        if (request.getStatus() == TaxiRequest.Status.GROUPED) {
            DynamicArray<TaxiGroup> allGroups = groups.findAll();
            for (int i = 0; i < allGroups.size(); i++) {
                TaxiGroup group = allGroups.get(i);
                if (!group.isCancelled() && group.removeMember(requestId)) break;
            }
        }
        return requests.cancel(requestId);
    }

    public void cancelGroup(String groupId) {
        TaxiGroup group = groups.findById(groupId);
        if (group == null) throw new IllegalArgumentException("Group not found: " + groupId);
        group.cancel();
    }

    public DynamicArray<TaxiGroup> all() { return groups.findAll(); }

    private TaxiRequest requireWaitingRequest(String id) {
        TaxiRequest request = requests.find(id);
        if (request == null) throw new IllegalArgumentException("Request not found: " + id);
        if (request.getStatus() != TaxiRequest.Status.WAITING)
            throw new IllegalStateException("Request is not waiting: " + id + " (" + request.getStatus() + ")");
        return request;
    }
}
