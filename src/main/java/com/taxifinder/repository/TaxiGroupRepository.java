package com.taxifinder.repository;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.dsa.HashTable;
import com.taxifinder.model.TaxiGroup;

public final class TaxiGroupRepository {
    private final DynamicArray<TaxiGroup> all = new DynamicArray<>();
    private final HashTable<String, TaxiGroup> byId = new HashTable<>();

    public void save(TaxiGroup group) {
        if (group == null) throw new IllegalArgumentException("Group is required");
        if (byId.containsKey(group.getId())) throw new IllegalArgumentException("Duplicate group id: " + group.getId());
        all.add(group); byId.put(group.getId(), group);
    }
    public TaxiGroup findById(String id) { return byId.get(id); }
    public DynamicArray<TaxiGroup> findAll() {
        DynamicArray<TaxiGroup> copy = new DynamicArray<>();
        for (int i = 0; i < all.size(); i++) copy.add(all.get(i));
        return copy;
    }
}
