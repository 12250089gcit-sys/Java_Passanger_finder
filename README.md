# Taxi Passenger Finder — DSA Core (Java 21)

A Java 21 semester project for the Taxi Passenger Finder proposal. The console DSA demonstration runs in memory; the frontend HTTP API saves its account and ride data locally in `data/taxi-finder.json` between runs. This prototype does not use a database.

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

### Run the frontend with the Java API

From the project root, start the HTTP server (Maven downloads the Gson JSON library on first run):

```bash
mvn compile
mvn exec:java -Dexec.mainClass="com.taxifinder.ApiServer"
```

Then open [http://localhost:8080](http://localhost:8080). The frontend calls the Java API for registration, login, ride groups, requests, preferences, profile photos, and notifications. The API saves its state locally so rides remain available after refreshes and server restarts. Password recovery emails a one-time code through Resend when `RESEND_API_KEY` and `RESEND_FROM` are configured. Codes expire after 10 minutes, allow five attempts, and create a fresh sign-in session before opening the rides dashboard. For local-only development, set `RESET_CODE_CONSOLE=true` to print codes in the Java server console when email settings are missing. Without email settings or that local-only option, password reset reports that email delivery is unavailable and does not create a code.

To enable email delivery, create a Resend API key and verify the sender domain you want to use. For a Render deployment, open the service's **Environment** settings and add `RESEND_API_KEY` as a secret and `RESEND_FROM` as the sender address, for example `Taxi Passenger Finder <reset@your-verified-domain.com>`. Save the settings and redeploy the service. Do not put the API key in source files or share it in chat. For local development, set:

```powershell
$env:RESEND_API_KEY = "re_your_send_only_key"
$env:RESEND_FROM = "Taxi Passenger Finder <reset@your-verified-domain.com>"
mvn exec:java -Dexec.mainClass="com.taxifinder.ApiServer"
```

Keep the key private and out of source files. Accounts use their login email for reset codes. The app sends that address and the code to Resend to deliver the message. To enable console codes only for local testing, set `$env:RESET_CODE_CONSOLE = "true"` before starting the Java API; do not enable this on a hosted deployment.

The frontend and API use these routes: `GET /api/locations`, `POST /api/register`, `POST /api/login`, `POST /api/forgot-password`, `POST /api/reset-password`, `GET /api/me`, `POST /api/logout`, `GET/POST /api/groups`, `GET /api/groups/{id}`, `POST /api/groups/{id}/join`, `GET /api/requests`, `PUT/DELETE /api/requests/{id}`, `PUT /api/me/preferences`, `PUT /api/me/email`, `POST /api/me/password`, `POST /api/me/photo`, and the notification routes under `/api/notifications`.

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

## Architecture notes

`ApiServer` exposes the routes used by the frontend and saves API records in a local JSON file. The original `service` and `repository` classes continue to power the console DSA demonstration; connecting those classes directly to the API is a follow-up refactor. The API is still a classroom prototype, not a hosted multi-user database.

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

- The console DSA demo has no persistence; the frontend API stores its records in `data/taxi-finder.json`.
- Production-grade authentication, real-time notifications, payments, GPS, real taxi booking, and graph-based routes are not implemented because the project is focused on DSA core functionality. Password reset email can be enabled with the Resend settings above.
