package com.taxifinder;

import com.taxifinder.algorithms.SearchingAlgorithms;
import com.taxifinder.algorithms.SortingAlgorithms;
import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.dsa.PriorityQueue;
import com.taxifinder.dsa.Stack;
import com.taxifinder.model.*;
import com.taxifinder.repository.*;
import com.taxifinder.service.*;

import java.time.LocalDate;
import java.time.LocalTime;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        System.out.println("=== Taxi Passenger Finder: DSA demonstration ===");
        System.out.println("In-memory only; all data resets when the program exits.\n");

        PassengerRepository passengerRepo = new PassengerRepository();
        RequestRepository requestRepo = new RequestRepository();
        TaxiGroupRepository groupRepo = new TaxiGroupRepository();
        PassengerService passengers = new PassengerService(passengerRepo);
        RequestService requests = new RequestService(requestRepo);
        MatchingService matching = new MatchingService(requests, 45);
        TaxiGroupService groups = new TaxiGroupService(groupRepo, requests);

        Passenger p1 = new Passenger("P001", "Asha", "asha@example.test");
        Passenger p2 = new Passenger("P002", "Karma", "karma@example.test");
        Passenger p3 = new Passenger("P003", "Tashi", "tashi@example.test");
        Passenger p4 = new Passenger("P004", "Pema", "pema@example.test");
        passengers.register(p1); passengers.register(p2); passengers.register(p3); passengers.register(p4);

        LocalDate date = LocalDate.now().plusDays(1);
        TaxiRequest r1 = new TaxiRequest("R001", p1, "College", "Town", date, LocalTime.of(9, 0), 1);
        TaxiRequest r2 = new TaxiRequest("R002", p2, "College", "Town", date, LocalTime.of(9, 20), 1);
        TaxiRequest r3 = new TaxiRequest("R003", p3, "College", "Town", date, LocalTime.of(9, 35), 2);
        TaxiRequest r4 = new TaxiRequest("R004", p4, "Town", "College", date, LocalTime.of(9, 10), 1);
        requests.create(r1); requests.create(r2); requests.create(r3); requests.create(r4);

        System.out.println("1) Search by destination using custom HashTable index:");
        DynamicArray<TaxiRequest> destinationResults = requests.byDestination("Town");
        for (int i = 0; i < destinationResults.size(); i++) System.out.println("   " + destinationResults.get(i));

        System.out.println("\n2) Linear search by request ID:");
        TaxiRequest found = SearchingAlgorithms.linearSearchById(requests.all(), "R003");
        System.out.println("   Found: " + found);

        System.out.println("\n3) Sort requests by departure time using custom merge sort:");
        DynamicArray<TaxiRequest> sorted = requests.all();
        SortingAlgorithms.sortRequestsByTime(sorted);
        for (int i = 0; i < sorted.size(); i++) System.out.println("   " + sorted.get(i).getId() + " at " + sorted.get(i).getDepartureTime());

        System.out.println("\n4) Match candidates for R001 (same pickup/destination/date, within 45 minutes):");
        DynamicArray<MatchResult> matches = matching.findMatches("R001");
        for (int i = 0; i < matches.size(); i++) System.out.println("   " + matches.get(i));
        if (matches.isEmpty()) System.out.println("   No compatible passengers found.");

        System.out.println("\n5) FIFO waiting queue:");
        System.out.println("   Waiting queue size before processing: " + requests.waitingQueueSize());
        TaxiRequest next = requests.nextWaitingRequest();
        System.out.println("   Next waiting request (FIFO): " + (next == null ? "none" : next.getId()));
        // Restore its waiting status is not needed; it remains WAITING and can still be used in this demo.

        System.out.println("\n6) Create a taxi group and join a compatible request:");
        TaxiGroup group = groups.create("R001", 3);
        boolean joined = groups.join(group.getId(), "R002", 45);
        System.out.println("   Joined R002? " + joined);
        System.out.println("   " + group);
        System.out.println("   Available seats: " + group.getAvailableSeats());

        System.out.println("\n7) Seat-capacity check:");
        boolean joinedLarge = groups.join(group.getId(), "R003", 45);
        System.out.println("   Joined R003 (needs 2 seats)? " + joinedLarge);
        System.out.println("   " + group);

        System.out.println("\n8) Custom Stack demonstration:");
        Stack<String> actionHistory = new Stack<>();
        actionHistory.push("Created group " + group.getId());
        actionHistory.push("Added R002 to " + group.getId());
        System.out.println("   Most recent action: " + actionHistory.pop());

        System.out.println("\n9) Custom Priority Queue demonstration (not used for waiting; waiting is FIFO):");
        PriorityQueue<String> priorities = new PriorityQueue<>((a, b) -> Integer.compare(priority(a), priority(b)));
        priorities.offer("normal");
        priorities.offer("urgent");
        priorities.offer("low");
        System.out.println("   Highest priority item: " + priorities.poll());

        System.out.println("\nDemo complete.");
    }

    private static int priority(String label) {
        return switch (label) {
            case "urgent" -> 3;
            case "normal" -> 2;
            default -> 1;
        };
    }
}
