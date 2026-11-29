package com.taxifinder;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.Executors;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** HTTP adapter for the browser frontend. API state is saved locally between runs. */
public final class ApiServer {
    private static final Gson JSON = new Gson();
    private static final List<String> LOCATIONS = List.of("Town", "College");
    private static final Map<String, User> USERS = new LinkedHashMap<>();
    private static final Map<String, Group> GROUPS = new LinkedHashMap<>();
    private static final Map<String, String> TOKENS = new HashMap<>();
    private static final Map<String, ResetChallenge> RESET_CHALLENGES = new HashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int PASSWORD_HASH_ITERATIONS = 210_000;
    private static final HttpClient EMAIL_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Path FRONTEND = Path.of("frontend").toAbsolutePath().normalize();
    private static final Path DATA_FILE = Path.of("data", "taxi-finder.json").toAbsolutePath().normalize();

    static { loadState(); }

    private ApiServer() {}

    public static void main(String[] args) throws IOException {
        String configuredPort = System.getenv("PORT");
        int port = configuredPort != null && !configuredPort.isBlank()
                ? Integer.parseInt(configuredPort) : args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("0.0.0.0"), port), 0);
        server.createContext("/api", ApiServer::handleApi);
        server.createContext("/", ApiServer::handleStatic);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Taxi Passenger Finder running at http://localhost:" + port);
        System.out.println("API data is saved locally in data/taxi-finder.json.");
    }

    private static void handleApi(HttpExchange x) throws IOException {
        try {
            x.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            x.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
            x.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            if (x.getRequestMethod().equals("OPTIONS")) { x.sendResponseHeaders(204, -1); return; }
            JsonObject result = route(x);
            if (!x.getRequestMethod().equals("GET")) saveState();
            sendJson(x, 200, result);
        } catch (ApiError e) {
            sendJson(x, e.status, obj("error", e.getMessage()));
        } catch (DateTimeParseException | IllegalArgumentException e) {
            sendJson(x, 400, obj("error", e.getMessage() == null ? "Invalid request." : e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(x, 500, obj("error", "The server could not complete that request."));
        } finally { x.close(); }
    }

    private static synchronized JsonObject route(HttpExchange x) throws IOException {
        String method = x.getRequestMethod();
        String path = x.getRequestURI().getPath().replaceFirst("^/api/?", "").replaceAll("/$", "");
        String[] p = path.isEmpty() ? new String[0] : Arrays.stream(path.split("/")).map(ApiServer::decode).toArray(String[]::new);
        byte[] rawBody = readBody(x);
        JsonObject b = rawBody.length == 0 ? new JsonObject()
                : JsonParser.parseString(new String(rawBody, StandardCharsets.UTF_8)).getAsJsonObject();

        if (path.equals("locations") && method.equals("GET")) return obj("locations", JSON.toJsonTree(LOCATIONS));
        if (path.equals("register") && method.equals("POST")) {
            String name = str(b, "name").trim(), contact = str(b, "contact").trim(), password = str(b, "password");
            String enteredEmail = str(b, "email").trim();
            String recoveryEmail = enteredEmail.isEmpty() && isEmail(contact) ? contact : enteredEmail;
            if (name.isEmpty() || contact.isEmpty() || password.length() < 6) throw bad("Enter your name, student ID or email, and a password of at least 6 characters.");
            if (!recoveryEmail.isEmpty() && !isEmail(recoveryEmail)) throw bad("Enter a valid recovery email address.");
            if (USERS.values().stream().anyMatch(u -> u.contact.equalsIgnoreCase(contact))) throw bad("That student ID or email is already registered.");
            if (!recoveryEmail.isEmpty() && USERS.values().stream().anyMatch(u -> emailFor(u).equalsIgnoreCase(recoveryEmail))) throw bad("That recovery email is already linked to an account.");
            User u = new User(); u.id = id("u"); u.name = name; u.contact = contact; u.email = recoveryEmail; u.password = hashPassword(password);
            u.programme = str(b, "programme"); u.year = integer(b, "year", 0); u.gender = str(b, "gender");
            USERS.put(u.id, u); String token = token(u); return obj("token", token, "user", publicUser(u));
        }
        if (path.equals("login") && method.equals("POST")) {
            String contact = str(b, "contact").trim();
            String password = str(b, "password");
            User u = USERS.values().stream().filter(v -> v.contact.equalsIgnoreCase(contact) && passwordMatches(v.password, password)).findFirst().orElse(null);
            if (u == null) throw new ApiError(401, "Student ID/email or password is incorrect.");
            if (!u.password.startsWith("pbkdf2$")) u.password = hashPassword(password);
            return obj("token", token(u), "user", publicUser(u));
        }
        if (path.equals("logout") && method.equals("POST")) { TOKENS.remove(bearer(x)); return obj("ok", true); }
        if (path.equals("forgot-password") && method.equals("POST")) {
            String contact = str(b, "contact").trim();
            boolean sendEmail = emailConfigured();
            boolean allowConsoleCode = Boolean.parseBoolean(System.getenv("RESET_CODE_CONSOLE"));
            if (!sendEmail && !allowConsoleCode) {
                throw new ApiError(503, "Password reset email is not configured yet. Please contact the app administrator.");
            }
            String message = sendEmail
                    ? "If an account with this email exists, a reset code has been sent. It expires in 10 minutes."
                    : "For local testing, the reset code appears in the Java server console. It expires in 10 minutes.";
            if (!contact.isEmpty()) {
                User account = USERS.values().stream().filter(u -> u.contact.equalsIgnoreCase(contact) || emailFor(u).equalsIgnoreCase(contact)).findFirst().orElse(null);
                if (account != null) {
                    String recipient = emailFor(account);
                    if ((sendEmail && isEmail(recipient)) || (!sendEmail && allowConsoleCode)) {
                        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
                        String key = normalizeContact(account.contact);
                        RESET_CHALLENGES.put(key, new ResetChallenge(account.id, code, Instant.now().plusSeconds(600)));
                        if (sendEmail) {
                            try { sendResetEmail(recipient, code); }
                            catch (RuntimeException e) { RESET_CHALLENGES.remove(key); throw e; }
                        } else {
                            System.out.printf("[password reset] account %s · code %s · expires in 10 minutes%n", maskContact(account.contact), code);
                        }
                    }
                }
            }
            return obj("ok", true, "message", message);
        }
        if (path.equals("reset-password") && method.equals("POST")) {
            String contact = str(b, "contact").trim();
            User account = USERS.values().stream().filter(u -> u.contact.equalsIgnoreCase(contact) || emailFor(u).equalsIgnoreCase(contact)).findFirst().orElse(null);
            String key = account == null ? normalizeContact(contact) : normalizeContact(account.contact);
            ResetChallenge challenge = RESET_CHALLENGES.get(key);
            if (challenge == null || account == null || !challenge.userId.equals(account.id) || Instant.now().isAfter(challenge.expiresAt)) {
                RESET_CHALLENGES.remove(key); throw bad("That reset code is invalid or expired. Request a new code.");
            }
            if (challenge.attempts >= 5) { RESET_CHALLENGES.remove(key); throw bad("Too many attempts. Request a new reset code."); }
            String code = str(b, "code");
            if (!MessageDigest.isEqual(challenge.code.getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8))) {
                challenge.attempts++;
                if (challenge.attempts >= 5) RESET_CHALLENGES.remove(key);
                throw bad(challenge.attempts >= 5 ? "Too many attempts. Request a new reset code." : "That reset code is invalid or expired. Request a new code.");
            }
            String password = str(b, "password");
            if (password.length() < 6) throw bad("New password must be at least 6 characters.");
            account.password = hashPassword(password);
            RESET_CHALLENGES.remove(key);
            TOKENS.entrySet().removeIf(entry -> entry.getValue().equals(account.id));
            return obj("ok", true, "token", token(account), "user", publicUser(account));
        }

        User user = current(x);
        if (path.equals("me") && method.equals("GET")) return obj("user", publicUser(user));
        if (path.equals("me/preferences") && method.equals("PUT")) {
            if (b.has("alerts")) user.alerts = b.get("alerts").getAsBoolean();
            if (b.has("autoAlert")) user.autoAlert = b.get("autoAlert").getAsBoolean();
            if (b.has("coPassenger")) { String v = str(b, "coPassenger"); if (!Set.of("coed", "women", "men").contains(v)) throw bad("Invalid co-passenger preference."); user.coPassenger = v; }
            return obj("user", publicUser(user));
        }
        if (path.equals("me/email") && method.equals("PUT")) {
            String email = str(b, "email").trim();
            if (!isEmail(email)) throw bad("Enter a valid recovery email address.");
            if (!passwordMatches(user.password, str(b, "password"))) throw bad("Current password is incorrect.");
            if (USERS.values().stream().anyMatch(u -> !u.id.equals(user.id) && emailFor(u).equalsIgnoreCase(email))) throw bad("That recovery email is already linked to another account.");
            user.email = email;
            return obj("user", publicUser(user));
        }
        if (path.equals("me/password") && method.equals("POST")) {
            if (!passwordMatches(user.password, str(b, "current"))) throw bad("Current password is incorrect.");
            if (str(b, "next").length() < 6) throw bad("New password must be at least 6 characters.");
            user.password = hashPassword(str(b, "next")); return obj("ok", true);
        }
        if (path.equals("me/photo") && method.equals("POST")) { user.photo = str(b, "photo"); return obj("user", publicUser(user)); }
        if (path.equals("notifications") && method.equals("GET")) return obj("notifications", JSON.toJsonTree(user.notifications));
        if (path.equals("notifications/read") && method.equals("POST")) { user.notifications.forEach(n -> n.read = true); return obj("ok", true); }
        if (path.equals("groups") && method.equals("GET")) return listGroups(x, user);
        if (path.equals("groups") && method.equals("POST")) return createGroup(b, user);
        if (p.length == 2 && p[0].equals("groups") && method.equals("GET")) {
            Group g = group(p[1]); return obj("group", groupView(g, user));
        }
        if (p.length == 3 && p[0].equals("groups") && p[2].equals("join") && method.equals("POST")) return join(p[1], b, user);
        if (p.length == 4 && p[0].equals("groups") && p[2].equals("join-requests") && method.equals("PUT")) return decideJoinRequest(p[1], p[3], b, user);
        if (p.length == 4 && p[0].equals("groups") && p[2].equals("join-requests") && method.equals("DELETE")) return withdrawJoinRequest(p[1], p[3], user);
        if (path.equals("requests") && method.equals("GET")) return requests(user);
        if (p.length == 2 && p[0].equals("requests") && method.equals("DELETE")) return cancel(p[1], user);
        if (p.length == 2 && p[0].equals("requests") && method.equals("PUT")) return modify(p[1], b, user);
        throw new ApiError(404, "Unknown API route: " + method + " /api/" + path);
    }

    private static byte[] readBody(HttpExchange x) throws IOException { return x.getRequestBody().readAllBytes(); }

    private static void loadState() {
        if (!Files.isRegularFile(DATA_FILE)) return;
        try {
            State state = JSON.fromJson(Files.readString(DATA_FILE, StandardCharsets.UTF_8), State.class);
            if (state == null) return;
            if (state.users != null) USERS.putAll(state.users);
            if (state.groups != null) GROUPS.putAll(state.groups);
            if (state.tokens != null) TOKENS.putAll(state.tokens);
            boolean migratedLocations = false;
            for (Group group : GROUPS.values()) {
                if (group.joinRequests == null) group.joinRequests = new ArrayList<>();
                String pickup = currentLocation(group.pickup), destination = currentLocation(group.destination);
                if (!Objects.equals(group.pickup, pickup) || !Objects.equals(group.destination, destination)) {
                    group.pickup = pickup;
                    group.destination = destination;
                    migratedLocations = true;
                }
            }
            if (migratedLocations) saveState();
            System.out.printf("Loaded %d accounts and %d rides from %s%n", USERS.size(), GROUPS.size(), DATA_FILE);
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not load saved ride data: " + e.getMessage());
        }
    }

    private static String currentLocation(String location) {
        if (location == null) return "Town";
        return switch (location.trim().toLowerCase(Locale.ROOT)) {
            case "town", "clock tower" -> "Town";
            case "college", "royal campus hub", "main gate" -> "College";
            default -> location;
        };
    }

    private static String hashPassword(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] hash = derivePasswordHash(password, salt, PASSWORD_HASH_ITERATIONS);
        return "pbkdf2$" + PASSWORD_HASH_ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(hash);
    }

    private static boolean passwordMatches(String stored, String candidate) {
        if (stored == null) return false;
        if (!stored.startsWith("pbkdf2$")) {
            return MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
        }
        try {
            String[] parts = stored.split("\\$", -1);
            if (parts.length != 4) return false;
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            if (iterations < 1 || salt.length < 8 || expected.length != 32) return false;
            byte[] actual = derivePasswordHash(candidate, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] derivePasswordHash(String password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static void saveState() {
        try {
            Files.createDirectories(DATA_FILE.getParent());
            Path temp = DATA_FILE.resolveSibling(DATA_FILE.getFileName() + ".tmp");
            Files.writeString(temp, JSON.toJson(new State(USERS, GROUPS, TOKENS)), StandardCharsets.UTF_8);
            try { Files.move(temp, DATA_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, DATA_FILE, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) {
            throw new IllegalStateException("Could not save ride data: " + e.getMessage(), e);
        }
    }

    private static JsonObject listGroups(HttpExchange x, User user) {
        Map<String, String> q = query(x.getRequestURI().getRawQuery());
        String pickup = q.getOrDefault("pickup", ""), dest = q.getOrDefault("destination", ""), date = q.getOrDefault("date", "");
        String time = q.getOrDefault("time", "00:00"), type = q.getOrDefault("type", "");
        boolean hasTimeFilter = q.containsKey("time") && !q.get("time").isBlank();
        int seats = parseInt(q.get("seats"), 1);
        List<Group> found = new ArrayList<>();
        for (Group g : GROUPS.values()) {
            boolean isOwner = g.ownerId.equals(user.id);
            if ((!g.status.equals("WAITING") && !(isOwner && g.status.equals("GROUPED"))) || (!type.isEmpty() && !g.type.equals(type))) continue;
            if ((!pickup.isEmpty() && !pickup.equals("*") && !g.pickup.equalsIgnoreCase(pickup))
                    || (!dest.isEmpty() && !dest.equals("*") && !g.destination.equalsIgnoreCase(dest))
                    || (!date.isEmpty() && !g.date.equals(date))
                    || (hasTimeFilter && minutes(g.time, time) > 45) || (!isOwner && g.seatsLeft() < seats)) continue;
            if (!isOwner && !user.coPassenger.equals("coed") && g.members.stream().filter(m -> !m.userId.equals(user.id)).anyMatch(m -> {
                User member = USERS.get(m.userId); return member == null || !member.gender.equals(user.coPassenger.equals("women") ? "female" : "male");
            })) continue;
            found.add(g);
        }
        String sort = q.get("sort");
        if ("match".equals(sort)) found.sort(Comparator.comparingLong(g -> minutes(g.time, time)));
        else if ("dest".equals(sort)) found.sort(Comparator.comparing(g -> g.destination));
        else found.sort(Comparator.comparing(g -> g.time));
        return obj("groups", JSON.toJsonTree(found.stream().map(g -> groupView(g, user)).toList()));
    }

    private static JsonObject createGroup(JsonObject b, User user) {
        String type = "taxi".equals(str(b, "type")) ? "taxi" : "looking";
        String pickup = str(b, "pickup").trim(), dest = str(b, "destination").trim(), date = str(b, "date"), time = str(b, "time");
        int seats = integer(b, "seats", 0);
        if (!LOCATIONS.contains(pickup) || !LOCATIONS.contains(dest) || pickup.equals(dest)) throw bad("Choose a valid pickup and destination.");
        LocalDate d = LocalDate.parse(date); LocalTime.parse(time);
        if (d.isBefore(LocalDate.now())) throw bad("Choose a valid future travel date and time.");
        if (seats < 1 || seats > 3) throw bad("Choose between 1 and 3 seats.");
        Group g = new Group(); g.id = id("g"); g.ownerId = user.id; g.type = type; g.pickup = pickup; g.destination = dest; g.date = date; g.time = time;
        g.capacity = type.equals("taxi") ? seats : 4; g.members.add(new Member(user.id, type.equals("looking") ? seats : 0));
        GROUPS.put(g.id, g); return obj("group", groupView(g, user));
    }

    private static JsonObject join(String id, JsonObject b, User user) {
        Group g = group(id); int passengers = integer(b, "passengers", 1);
        if (!g.status.equals("WAITING")) throw bad("This ride is no longer available.");
        if (g.ownerId.equals(user.id) || g.members.stream().anyMatch(m -> m.userId.equals(user.id))) throw bad("You are already part of this ride.");
        if (passengers < 1 || passengers > g.seatsLeft()) throw bad("Not enough seats are available.");
        if (g.joinRequests.stream().anyMatch(r -> r.userId.equals(user.id) && r.status.equals("PENDING"))) throw bad("You already have a pending request for this ride.");
        JoinRequest request = new JoinRequest(id("jr"), user.id, passengers);
        g.joinRequests.add(request);
        User owner = USERS.get(g.ownerId); if (owner != null) owner.notifications.add(new Note(id("n"), user.name + " requested to join your ride."));
        return obj("request", joinRequestView(g, request), "group", groupView(g, user));
    }

    private static JsonObject decideJoinRequest(String groupId, String requestId, JsonObject b, User user) {
        Group g = group(groupId); if (!g.ownerId.equals(user.id)) throw new ApiError(403, "Only the ride owner can review join requests.");
        JoinRequest request = g.joinRequests.stream().filter(r -> r.id.equals(requestId)).findFirst().orElseThrow(() -> new ApiError(404, "Join request not found."));
        if (!request.status.equals("PENDING")) throw bad("This request has already been reviewed.");
        String decision = str(b, "decision");
        if (!decision.equals("approved") && !decision.equals("rejected")) throw bad("Choose approve or reject.");
        User requester = USERS.get(request.userId);
        if (decision.equals("approved")) {
            if (!g.status.equals("WAITING") || request.passengers > g.seatsLeft()) throw bad("There are not enough seats available to approve this request.");
            g.members.add(new Member(request.userId, request.passengers));
            if (g.seatsLeft() == 0) g.status = "GROUPED";
            request.status = "APPROVED";
        } else request.status = "REJECTED";
        if (requester != null) requester.notifications.add(new Note(id("n"), decision.equals("approved") ? "Your request to join " + g.pickup + " to " + g.destination + " was approved." : "Your request to join " + g.pickup + " to " + g.destination + " was declined."));
        return obj("ok", true, "group", groupView(g, user));
    }

    private static JsonObject withdrawJoinRequest(String groupId, String requestId, User user) {
        Group g = group(groupId);
        JoinRequest request = g.joinRequests.stream().filter(r -> r.id.equals(requestId) && r.userId.equals(user.id)).findFirst().orElseThrow(() -> new ApiError(404, "Join request not found."));
        if (!request.status.equals("PENDING")) throw bad("Only pending requests can be withdrawn.");
        request.status = "WITHDRAWN";
        User owner = USERS.get(g.ownerId); if (owner != null) owner.notifications.add(new Note(id("n"), user.name + " withdrew a ride request."));
        return obj("ok", true);
    }

    private static JsonObject joinRequestView(Group g, JoinRequest request) {
        User requester = USERS.get(request.userId);
        return obj("id", request.id, "groupId", g.id, "pickup", g.pickup, "destination", g.destination, "date", g.date, "time", g.time,
                "owner", USERS.containsKey(g.ownerId) ? USERS.get(g.ownerId).name : "Ride owner", "requester", requester == null ? "Student" : requester.name,
                "passengers", request.passengers, "status", request.status.toLowerCase(Locale.ROOT));
    }

    private static JsonObject requests(User user) {
        List<JsonObject> active = new ArrayList<>(), history = new ArrayList<>(), incoming = new ArrayList<>(), outgoing = new ArrayList<>();
        for (Group g : GROUPS.values()) {
            for (JoinRequest jr : g.joinRequests) if (jr.status.equals("PENDING")) {
                if (g.ownerId.equals(user.id)) incoming.add(joinRequestView(g, jr));
                else if (jr.userId.equals(user.id)) outgoing.add(joinRequestView(g, jr));
            }
            Member member = g.members.stream().filter(m -> m.userId.equals(user.id)).findFirst().orElse(null); if (member == null) continue;
            JsonObject row = obj("id", g.id, "groupId", g.id, "pickup", g.pickup, "destination", g.destination, "date", g.date,
                    "time", g.time, "capacity", g.capacity, "seatsLeft", g.seatsLeft(), "taken", g.seatsUsed(), "share", 0,
                    "passengers", member.passengers, "isOwner", g.ownerId.equals(user.id), "members", memberViews(g, user));
            if (g.status.equals("CANCELLED")) { row.addProperty("status", "Cancelled"); history.add(row); } else active.add(row);
        }
        return obj("active", JSON.toJsonTree(active), "history", JSON.toJsonTree(history), "incoming", JSON.toJsonTree(incoming), "outgoing", JSON.toJsonTree(outgoing));
    }

    private static JsonObject cancel(String id, User user) {
        Group g = group(id); Member member = g.members.stream().filter(m -> m.userId.equals(user.id)).findFirst().orElse(null);
        if (member == null) throw new ApiError(404, "Request not found.");
        if (g.ownerId.equals(user.id)) {
            g.status = "CANCELLED";
            for (Member m : g.members) if (!m.userId.equals(user.id)) USERS.get(m.userId).notifications.add(new Note(id("n"), "A ride you joined was cancelled."));
        } else { g.members.remove(member); if (g.status.equals("GROUPED") && g.seatsLeft() > 0) g.status = "WAITING"; }
        return obj("ok", true);
    }

    private static JsonObject modify(String id, JsonObject b, User user) {
        Group g = group(id); Member m = g.members.stream().filter(v -> v.userId.equals(user.id)).findFirst().orElse(null);
        if (m == null) throw new ApiError(404, "Request not found.");
        if (g.ownerId.equals(user.id) && !str(b, "time").isBlank()) { LocalTime.parse(str(b, "time")); g.time = str(b, "time"); }
        if (b.has("passengers")) { int n = integer(b, "passengers", 0); if (n < 1 || g.seatsUsed() - m.passengers + n > g.capacity) throw bad("Requested seats exceed the available taxi capacity."); m.passengers = n; }
        return obj("group", groupView(g, user));
    }

    private static JsonObject groupView(Group g, User viewer) {
        User owner = USERS.get(g.ownerId); boolean mine = g.members.stream().anyMatch(m -> m.userId.equals(viewer.id));
        JoinRequest request = g.joinRequests.stream().filter(r -> r.userId.equals(viewer.id) && r.status.equals("PENDING")).findFirst().orElse(null);
        return obj("id", g.id, "groupId", g.id, "type", g.type, "pickup", g.pickup, "destination", g.destination, "date", g.date, "time", g.time,
                "capacity", g.capacity, "seatsLeft", g.seatsLeft(), "taken", g.seatsUsed(), "owner", owner == null ? "Taxi provider" : owner.name,
                "ownerVerified", false, "perSeat", 0, "isMember", mine, "isOwner", g.ownerId.equals(viewer.id), "joinRequestStatus", request == null ? "" : request.status.toLowerCase(Locale.ROOT), "members", memberViews(g, viewer));
    }

    private static List<JsonObject> memberViews(Group g, User viewer) {
        boolean canSee = g.members.stream().anyMatch(m -> m.userId.equals(viewer.id)); List<JsonObject> out = new ArrayList<>();
        for (Member m : g.members) { User u = USERS.get(m.userId); if (u != null) out.add(obj("name", u.name, "passengers", m.passengers, "you", u.id.equals(viewer.id), "contact", canSee ? u.contact : "")); }
        return out;
    }

    private static JsonObject publicUser(User u) {
        return obj("id", u.id, "name", u.name, "contact", u.contact, "email", emailFor(u), "programme", u.programme, "year", u.year,
                "gender", u.gender, "institution", "Royal University of Bhutan", "photo", u.photo, "alerts", u.alerts,
                "autoAlert", u.autoAlert, "coPassenger", u.coPassenger);
    }

    private static Group group(String id) { Group g = GROUPS.get(id); if (g == null) throw new ApiError(404, "Ride not found."); return g; }
    private static User current(HttpExchange x) { String userId = TOKENS.get(bearer(x)); User user = USERS.get(userId); if (user == null) throw new ApiError(401, "Please sign in to continue."); return user; }
    private static String token(User u) { String token = UUID.randomUUID().toString(); TOKENS.put(token, u.id); return token; }
    private static String bearer(HttpExchange x) { String h = x.getRequestHeaders().getFirst("Authorization"); return h != null && h.startsWith("Bearer ") ? h.substring(7) : ""; }

    private static void handleStatic(HttpExchange x) throws IOException {
        String raw = x.getRequestURI().getPath(); if (raw.equals("/")) raw = "/index.html";
        Path file = FRONTEND.resolve(raw.substring(1)).normalize();
        if (!file.startsWith(FRONTEND) || !Files.isRegularFile(file)) { x.sendResponseHeaders(404, -1); x.close(); return; }
        String type = Files.probeContentType(file); if (type == null) type = "application/octet-stream";
        x.getResponseHeaders().set("Content-Type", type + (type.startsWith("text/") || type.contains("javascript") ? "; charset=utf-8" : ""));
        byte[] data = Files.readAllBytes(file); x.sendResponseHeaders(200, data.length); x.getResponseBody().write(data); x.close();
    }

    private static Map<String,String> query(String raw) { Map<String,String> out = new HashMap<>(); if (raw != null) for (String part : raw.split("&")) { String[] kv = part.split("=",2); out.put(decode(kv[0]), kv.length > 1 ? decode(kv[1]) : ""); } return out; }
    private static String decode(String s) { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
    private static long minutes(String a, String b) { return Math.abs(java.time.Duration.between(LocalTime.parse(a), LocalTime.parse(b)).toMinutes()); }
    private static String id(String prefix) { return prefix + "-" + UUID.randomUUID().toString().substring(0, 12); }
    private static String normalizeContact(String contact) { return contact.trim().toLowerCase(Locale.ROOT); }
    private static String maskContact(String contact) {
        int at = contact.indexOf('@');
        return at > 0 ? contact.charAt(0) + "***" + contact.substring(at) : "***" + contact.substring(Math.max(0, contact.length() - 2));
    }
    private static int parseInt(String s, int fallback) { try { return Integer.parseInt(s); } catch (RuntimeException e) { return fallback; } }
    private static int integer(JsonObject o, String k, int fallback) { try { return o.has(k) ? o.get(k).getAsInt() : fallback; } catch (RuntimeException e) { return fallback; } }
    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
    private static JsonObject obj(Object... kv) { JsonObject o = new JsonObject(); for (int i=0;i<kv.length;i+=2) o.add(kv[i].toString(), kv[i+1] instanceof com.google.gson.JsonElement je ? je : JSON.toJsonTree(kv[i+1])); return o; }
    private static ApiError bad(String s) { return new ApiError(400, s); }
    private static void sendJson(HttpExchange x, int status, JsonObject body) throws IOException { byte[] bytes = JSON.toJson(body).getBytes(StandardCharsets.UTF_8); x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8"); x.sendResponseHeaders(status, bytes.length); x.getResponseBody().write(bytes); }

    private static boolean emailConfigured() {
        String key = System.getenv("RESEND_API_KEY");
        String from = System.getenv("RESEND_FROM");
        return key != null && !key.isBlank() && from != null && !from.isBlank();
    }

    private static String emailFor(User user) {
        if (user.email != null && !user.email.isBlank()) return user.email.trim();
        return isEmail(user.contact) ? user.contact.trim() : "";
    }

    private static boolean isEmail(String value) {
        return value != null && value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    private static void sendResetEmail(String recipient, String code) {
        String key = System.getenv("RESEND_API_KEY"), from = System.getenv("RESEND_FROM");
        if (from == null || from.isBlank()) throw new ApiError(503, "Email is not configured yet. Set RESEND_FROM on the Java server.");
        JsonObject email = obj("from", from, "to", List.of(recipient), "subject", "Your Taxi Passenger Finder reset code",
                "text", "Your password reset code is " + code + ". It expires in 10 minutes. If you did not request this, ignore this email.");
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                .timeout(Duration.ofSeconds(15)).header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(email), StandardCharsets.UTF_8)).build();
        try {
            HttpResponse<String> response = EMAIL_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                System.err.println("Reset email provider returned HTTP " + response.statusCode());
                throw new ApiError(502, "We could not send the reset email. Check the Java server email settings and try again.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiError(502, "Email sending was interrupted. Please try again.");
        } catch (IOException e) {
            throw new ApiError(502, "We could not reach the email service. Please try again.");
        }
    }

    private static final class ApiError extends RuntimeException { final int status; ApiError(int status, String message) { super(message); this.status=status; } }
    private static final class State {
        Map<String, User> users; Map<String, Group> groups; Map<String, String> tokens;
        State(Map<String, User> users, Map<String, Group> groups, Map<String, String> tokens) { this.users=users; this.groups=groups; this.tokens=tokens; }
    }
    private static final class ResetChallenge {
        final String userId, code; final Instant expiresAt; int attempts;
        ResetChallenge(String userId, String code, Instant expiresAt) { this.userId=userId; this.code=code; this.expiresAt=expiresAt; }
    }
    private static final class User {
        String id, name, contact, email="", password, programme="", gender="", photo="", coPassenger="coed"; int year;
        boolean alerts=true, autoAlert=true; final List<Note> notifications=new ArrayList<>();
    }
    private static final class Note { String id, text, at; boolean read; Note(String id,String text){this.id=id;this.text=text;this.at=java.time.LocalDateTime.now().toString();} }
    private static final class Member { final String userId; int passengers; Member(String userId,int passengers){this.userId=userId;this.passengers=passengers;} }
    private static final class JoinRequest { final String id, userId; final int passengers; String status="PENDING"; JoinRequest(String id,String userId,int passengers){this.id=id;this.userId=userId;this.passengers=passengers;} }
    private static final class Group {
        String id, ownerId, type, pickup, destination, date, time, status="WAITING"; int capacity; final List<Member> members=new ArrayList<>();
        List<JoinRequest> joinRequests=new ArrayList<>();
        int seatsUsed(){return members.stream().mapToInt(m->m.passengers).sum();} int seatsLeft(){return Math.max(0,capacity-seatsUsed());}
    }
}
