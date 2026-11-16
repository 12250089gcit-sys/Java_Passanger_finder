package com.taxifinder.service;

import com.taxifinder.model.Passenger;
import com.taxifinder.repository.PassengerRepository;

public final class PassengerService {
    private final PassengerRepository repository;
    public PassengerService(PassengerRepository repository) { this.repository = repository; }
    public void register(Passenger passenger) { repository.save(passenger); }
    public Passenger find(String id) { return repository.findById(id); }
}
