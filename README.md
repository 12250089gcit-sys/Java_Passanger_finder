# Taxi Passenger Finder — DSA Core (Java 21)

A UI-free, API-ready semester-project implementation for the Taxi Passenger Finder proposal. It runs fully in memory: there is **no database, file persistence, or network/API layer**. All records disappear when the process exits.

## Requirements implemented

- Passenger and taxi-request models
- Custom Dynamic Array (resizable array)
- Custom singly Linked List
- Custom Hash Table (separate chaining)
- Custom FIFO Queue for waiting requests
- Custom Stack for reversible in-memory actions / demonstration
- Custom binary-heap Priority Queue (available as a DSA component; waiting requests themselves use FIFO)
- Custom searching, merge sorting, and passenger compatibility matching
- Taxi-group creation/join/leave/cancel and seat-capacity checks
- Runnable console demonstration

No graph or graph traversal implementation is included. The core DSA code does not use Java collection classes (`ArrayList`, `HashMap`, `LinkedList`, `Queue`, `Stack`, `PriorityQueue`, etc.). Java standard-library date/time and basic utility classes are allowed.

## Run

### Option 1: Maven
Install JDK 21 and Maven, then from this directory run:

```bash
mvn compile
mvn exec:java -Dexec.mainClass="com.taxifinder.Main"
```

The `exec:java` goal may require the Maven Exec plugin. If it is not available, use Option 2.

### Option 2: plain JDK 21
From the project root in PowerShell:

```powershell
New-Item -ItemType Directory -Force out
javac -d out (Get-ChildItem -Recurse src/main/java -Filter *.java).FullName
java -cp out com.taxifinder.Main
```

On Windows, if PowerShell does not accept the array form in your environment, compile from the project root with your IDE (VS Code/IntelliJ) by running `com.taxifinder.Main`.

## Package map

- `model/`: domain objects only
- `dsa/`: structures implemented from scratch
- `algorithms/`: search, sorting, and compatibility scoring
- `repository/`: in-memory repositories backed by custom structures
- `service/`: use-case/business logic; intended future API entry points
- `Main.java`: sample workflow

## Matching policy

1. A candidate cannot be the same request as the search request.
2. Cancelled or full requests are ignored.
3. Date must match.
4. Destination must match exactly (case-insensitive after trimming).
5. Pickup must match exactly (case-insensitive after trimming).
6. Departure times must be within the configurable tolerance.
7. Candidates are ranked by compatibility score, then by smaller time difference.

The score is intentionally simple and explainable for a DSA presentation:
- exact destination: 40 points
- exact pickup: 30 points
- time proximity: up to 30 points, decreasing linearly with the time difference
- only requests passing the hard filters are returned.

This is a classroom matching model, not a routing/navigation system. “Nearby” locations are not inferred because graph/map matching is out of scope.

## Architecture for later integration

A future REST controller or UI should call the `service` classes rather than directly manipulating DSA structures. Repositories are in-memory now; later, repository interfaces/implementations can be introduced for a database without changing the matching algorithm or UI contracts.

## Complexity highlights

- Dynamic array indexed read/write: `O(1)`; append amortized `O(1)`, resize `O(n)`
- Hash table average lookup/insert: `O(1)`; worst case `O(n)`
- FIFO queue enqueue/dequeue: `O(1)`
- Linked list append: `O(1)` with tail pointer; search `O(n)`
- Stack push/pop: `O(1)` amortized
- Binary heap priority queue insert/remove-highest-priority: `O(log n)`
- Merge sort: `O(n log n)`
- Linear search: `O(n)`
- Matching: `O(n)` candidates before sorting; ranking `O(m log m)` for `m` matches

## Notes

- This project intentionally has no persistence. Restarting the program resets all sample data.
- Authentication/password handling, real notifications, payments, GPS, real taxi booking, and graph-based routes are not implemented because the request is focused on DSA core functionality.
