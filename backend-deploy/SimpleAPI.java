import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.time.*;
import java.security.MessageDigest;

/**
 * Simplified BookMyShow REST API Server
 * No external dependencies - runs standalone
 */
public class SimpleAPI {
    
    private static final int PORT = getPort();
    private static HttpServer server;
    
    private static int getPort() {
        String port = System.getenv("PORT");
        return (port != null && !port.isEmpty()) ? Integer.parseInt(port) : 8080;
    }
    
    // In-memory storage
    private static final Map<String, User> users = new ConcurrentHashMap<>();
    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private static final Map<String, City> cities = new ConcurrentHashMap<>();
    private static final Map<String, Cinema> cinemas = new ConcurrentHashMap<>();
    private static final Map<String, Movie> movies = new ConcurrentHashMap<>();
    private static final Map<String, Show> shows = new ConcurrentHashMap<>();
    private static final Map<String, Seat> seats = new ConcurrentHashMap<>();
    private static final Map<String, Booking> bookings = new ConcurrentHashMap<>();
    
    // Seat locking for concurrent booking
    private static final Map<String, SeatLock> seatLocks = new ConcurrentHashMap<>();
    private static final long LOCK_TIMEOUT_MS = 5 * 60 * 1000; // 5 minutes
    
    public static void main(String[] args) throws Exception {
        initializeSampleData();
        startServer();
    }
    
    public static void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress(PORT), 0);
        
        // Auth endpoints
        server.createContext("/api/auth/login", new LoginHandler());
        server.createContext("/api/auth/register", new RegisterHandler());
        server.createContext("/api/auth/logout", new LogoutHandler());
        server.createContext("/api/auth/session", new SessionHandler());
        
        // Data endpoints
        server.createContext("/api/cities", new CitiesHandler());
        server.createContext("/api/movies", new MoviesHandler());
        server.createContext("/api/cinemas", new CinemasHandler());
        server.createContext("/api/shows", new ShowsHandler());
        server.createContext("/api/seats", new SeatsHandler());
        server.createContext("/api/bookings", new BookingsHandler());
        
        // Booking endpoints
        server.createContext("/api/book/lock", new LockSeatsHandler());
        server.createContext("/api/book/confirm", new ConfirmBookingHandler());
        server.createContext("/api/book/release", new ReleaseSeatsHandler());
        
        // Admin endpoints
        server.createContext("/api/admin/movie", new AdminMovieHandler());
        server.createContext("/api/admin/city", new AdminCityHandler());
        server.createContext("/api/admin/cinema", new AdminCinemaHandler());
        server.createContext("/api/admin/show", new AdminShowHandler());
        
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        
        System.out.println("\n==========================================");
        System.out.println("  🎬 BookMyShow API Server Started");
        System.out.println("  Running on http://localhost:" + PORT);
        System.out.println("==========================================");
        System.out.println("\nEndpoints:");
        System.out.println("  POST /api/auth/login      - Login");
        System.out.println("  POST /api/auth/register   - Register");
        System.out.println("  POST /api/auth/logout     - Logout");
        System.out.println("  GET  /api/auth/session    - Check session");
        System.out.println("  GET  /api/cities          - List cities");
        System.out.println("  GET  /api/movies          - List movies");
        System.out.println("  GET  /api/cinemas?city=X  - List cinemas");
        System.out.println("  GET  /api/shows?movieId=X - List shows");
        System.out.println("  GET  /api/seats?showId=X  - List seats");
        System.out.println("  GET  /api/bookings        - User bookings");
        System.out.println("  POST /api/book/lock       - Lock seats");
        System.out.println("  POST /api/book/confirm    - Confirm booking");
        System.out.println("  POST /api/book/release    - Release seats");
        System.out.println("  POST /api/admin/movie     - Add movie (Admin)");
        System.out.println("  POST /api/admin/city      - Add city (Admin)");
        System.out.println("  POST /api/admin/cinema    - Add theatre (Admin)");
        System.out.println("  POST /api/admin/show      - Add show (Admin)");
        System.out.println("\nTest credentials:");
        System.out.println("  Username: demo | Password: demo");
        System.out.println("  Username: admin | Password: admin123");
        System.out.println("==========================================\n");
        
        // Cleanup expired locks periodically
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        scheduler.scheduleAtFixedRate(SimpleAPI::cleanupExpiredLocks, 1, 1, TimeUnit.MINUTES);
    }
    
    // ==================== HELPER METHODS ====================
    
    private static void setCORSHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, X-Session-Id");
        exchange.getResponseHeaders().add("Access-Control-Expose-Headers", "X-Session-Id");
    }
    
    private static void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        setCORSHeaders(exchange);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
    
    private static Map<String, String> parseQueryParams(String query) {
        Map<String, String> params = new HashMap<>();
        if (query != null && !query.isEmpty()) {
            for (String param : query.split("&")) {
                String[] pair = param.split("=");
                if (pair.length == 2) {
                    params.put(URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                              URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
                }
            }
        }
        return params;
    }
    
    private static String readRequestBody(HttpExchange exchange) throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }
    
    private static Map<String, Object> parseJSON(String json) {
        Map<String, Object> map = new HashMap<>();
        if (json == null || json.trim().isEmpty()) return map;
        
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);
        
        StringBuilder key = new StringBuilder();
        StringBuilder value = new StringBuilder();
        boolean inKey = true;
        boolean inString = false;
        boolean inArray = false;
        int arrayDepth = 0;
        
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            
            if (c == '[') {
                inArray = true;
                arrayDepth++;
                if (!inKey) value.append(c);
                continue;
            }
            if (c == ']') {
                arrayDepth--;
                if (arrayDepth == 0) inArray = false;
                if (!inKey) value.append(c);
                continue;
            }
            
            if (inArray) {
                if (!inKey) value.append(c);
                continue;
            }
            
            if (c == '"') {
                inString = !inString;
                continue;
            }
            
            if (!inString) {
                if (c == ':') {
                    inKey = false;
                    continue;
                }
                if (c == ',') {
                    String k = key.toString().trim();
                    String v = value.toString().trim();
                    if (!k.isEmpty()) {
                        if (v.startsWith("[") && v.endsWith("]")) {
                            map.put(k, parseJSONArray(v));
                        } else {
                            map.put(k, v);
                        }
                    }
                    key = new StringBuilder();
                    value = new StringBuilder();
                    inKey = true;
                    continue;
                }
                if (Character.isWhitespace(c)) continue;
            }
            
            if (inKey) key.append(c);
            else value.append(c);
        }
        
        String k = key.toString().trim();
        String v = value.toString().trim();
        if (!k.isEmpty()) {
            if (v.startsWith("[") && v.endsWith("]")) {
                map.put(k, parseJSONArray(v));
            } else {
                map.put(k, v);
            }
        }
        
        return map;
    }
    
    private static List<String> parseJSONArray(String json) {
        List<String> list = new ArrayList<>();
        json = json.trim();
        if (json.startsWith("[")) json = json.substring(1);
        if (json.endsWith("]")) json = json.substring(0, json.length() - 1);
        
        StringBuilder item = new StringBuilder();
        boolean inString = false;
        
        for (char c : json.toCharArray()) {
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (c == ',' && !inString) {
                String val = item.toString().trim();
                if (!val.isEmpty()) list.add(val);
                item = new StringBuilder();
                continue;
            }
            if (!inString && Character.isWhitespace(c)) continue;
            item.append(c);
        }
        String val = item.toString().trim();
        if (!val.isEmpty()) list.add(val);
        
        return list;
    }
    
    private static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return password;
        }
    }
    
    private static String generateId() {
        return UUID.randomUUID().toString();
    }
    
    private static User getSessionUser(HttpExchange exchange) {
        String sessionId = exchange.getRequestHeaders().getFirst("X-Session-Id");
        if (sessionId != null) {
            Session session = sessions.get(sessionId);
            if (session != null && !session.isExpired()) {
                return users.get(session.userId);
            }
        }
        return null;
    }
    
    private static void cleanupExpiredLocks() {
        long now = System.currentTimeMillis();
        seatLocks.entrySet().removeIf(entry -> now - entry.getValue().timestamp > LOCK_TIMEOUT_MS);
    }
    
    // ==================== HANDLERS ====================
    
    static class LoginHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"success\": false, \"error\": \"Method not allowed\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String username = (String) data.get("username");
            String password = (String) data.get("password");
            
            if (username == null || password == null) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"Username and password required\"}");
                return;
            }
            
            User user = users.get(username.toLowerCase());
            if (user == null) {
                // Try email
                user = users.values().stream()
                    .filter(u -> u.email.equalsIgnoreCase(username))
                    .findFirst().orElse(null);
            }
            
            if (user == null || !user.passwordHash.equals(hashPassword(password))) {
                sendResponse(exchange, 401, "{\"success\": false, \"error\": \"Invalid credentials\"}");
                return;
            }
            
            String sessionId = generateId();
            sessions.put(sessionId, new Session(sessionId, user.id, System.currentTimeMillis()));
            
            String response = String.format(
                "{\"success\": true, \"sessionId\": \"%s\", \"user\": {\"id\": \"%s\", \"username\": \"%s\", \"name\": \"%s\", \"email\": \"%s\"}}",
                sessionId, user.id, user.username, user.name, user.email
            );
            
            exchange.getResponseHeaders().add("X-Session-Id", sessionId);
            sendResponse(exchange, 200, response);
        }
    }
    
    static class RegisterHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"success\": false, \"error\": \"Method not allowed\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String username = (String) data.get("username");
            String password = (String) data.get("password");
            String name = (String) data.get("name");
            String email = (String) data.get("email");
            String phone = (String) data.getOrDefault("phone", "");
            
            if (username == null || password == null || name == null || email == null) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"All fields are required\"}");
                return;
            }
            
            if (users.containsKey(username.toLowerCase())) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"Username already exists\"}");
                return;
            }
            
            boolean emailExists = users.values().stream()
                .anyMatch(u -> u.email.equalsIgnoreCase(email));
            if (emailExists) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"Email already registered\"}");
                return;
            }
            
            String id = generateId();
            User user = new User(id, username.toLowerCase(), hashPassword(password), name, email, phone);
            users.put(username.toLowerCase(), user);
            
            sendResponse(exchange, 201, "{\"success\": true, \"message\": \"Registration successful\"}");
        }
    }
    
    static class LogoutHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            String sessionId = exchange.getRequestHeaders().getFirst("X-Session-Id");
            if (sessionId != null) {
                sessions.remove(sessionId);
            }
            
            sendResponse(exchange, 200, "{\"success\": true}");
        }
    }
    
    static class SessionHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user != null) {
                String response = String.format(
                    "{\"valid\": true, \"user\": {\"id\": \"%s\", \"name\": \"%s\", \"email\": \"%s\"}}",
                    user.id, user.name, user.email
                );
                sendResponse(exchange, 200, response);
            } else {
                sendResponse(exchange, 200, "{\"valid\": false}");
            }
        }
    }
    
    static class CitiesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (City city : cities.values()) {
                if (!first) sb.append(",");
                sb.append(String.format("{\"id\": \"%s\", \"name\": \"%s\", \"state\": \"%s\"}",
                    city.id, city.name, city.state));
                first = false;
            }
            sb.append("]");
            
            sendResponse(exchange, 200, sb.toString());
        }
    }
    
    static class MoviesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Movie movie : movies.values()) {
                if (!first) sb.append(",");
                sb.append(String.format(
                    "{\"id\": \"%s\", \"title\": \"%s\", \"duration\": %d, \"language\": \"%s\", \"genre\": \"%s\"}",
                    movie.id, movie.title, movie.duration, movie.language, movie.genre));
                first = false;
            }
            sb.append("]");
            
            sendResponse(exchange, 200, sb.toString());
        }
    }
    
    static class CinemasHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String city = params.get("city");
            
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Cinema cinema : cinemas.values()) {
                if (city != null && !cinema.city.equalsIgnoreCase(city)) continue;
                if (!first) sb.append(",");
                sb.append(String.format(
                    "{\"id\": \"%s\", \"name\": \"%s\", \"city\": \"%s\", \"screens\": %d}",
                    cinema.id, cinema.name, cinema.city, cinema.screens));
                first = false;
            }
            sb.append("]");
            
            sendResponse(exchange, 200, sb.toString());
        }
    }
    
    static class ShowsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String movieId = params.get("movieId");
            String cinemaId = params.get("cinemaId");
            
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Show show : shows.values()) {
                if (movieId != null && !show.movieId.equals(movieId)) continue;
                if (cinemaId != null && !show.screenId.toLowerCase().contains(cinemaId.toLowerCase())) continue;
                
                Movie movie = movies.get(show.movieId);
                if (!first) sb.append(",");
                sb.append(String.format(
                    "{\"id\": \"%s\", \"movieId\": \"%s\", \"movieTitle\": \"%s\", \"screenId\": \"%s\", \"startTime\": \"%s\", \"availableSeats\": %d}",
                    show.id, show.movieId, movie != null ? movie.title : "Unknown", 
                    show.screenId, show.startTime.toString(), show.availableSeats));
                first = false;
            }
            sb.append("]");
            
            sendResponse(exchange, 200, sb.toString());
        }
    }
    
    static class SeatsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String showId = params.get("showId");
            
            if (showId == null) {
                sendResponse(exchange, 400, "{\"error\": \"showId required\"}");
                return;
            }
            
            Show show = shows.get(showId);
            if (show == null) {
                sendResponse(exchange, 404, "{\"error\": \"Show not found\"}");
                return;
            }
            
            StringBuilder sb = new StringBuilder("{\"showId\": \"" + showId + "\", \"seats\": [");
            boolean first = true;
            
            for (Seat seat : seats.values()) {
                if (!seat.showId.equals(showId)) continue;
                
                // Check if seat is locked by someone else
                String lockKey = showId + "_" + seat.id;
                SeatLock lock = seatLocks.get(lockKey);
                String status = seat.status;
                if (lock != null && System.currentTimeMillis() - lock.timestamp < LOCK_TIMEOUT_MS) {
                    status = "LOCKED";
                }
                
                if (!first) sb.append(",");
                sb.append(String.format(
                    "{\"id\": \"%s\", \"row\": %d, \"col\": %d, \"type\": \"%s\", \"price\": %.2f, \"status\": \"%s\"}",
                    seat.id, seat.row, seat.col, seat.type, seat.price, status));
                first = false;
            }
            sb.append("]}");
            
            sendResponse(exchange, 200, sb.toString());
        }
    }
    
    static class BookingsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null) {
                sendResponse(exchange, 401, "{\"error\": \"Authentication required\"}");
                return;
            }
            
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Booking booking : bookings.values()) {
                if (!booking.userId.equals(user.id)) continue;
                
                Show show = shows.get(booking.showId);
                Movie movie = show != null ? movies.get(show.movieId) : null;
                
                if (!first) sb.append(",");
                sb.append(String.format(
                    "{\"id\": \"%s\", \"movieTitle\": \"%s\", \"showTime\": \"%s\", \"cinema\": \"%s\", \"city\": \"%s\", \"seats\": %d, \"amount\": %.2f, \"status\": \"%s\", \"bookedAt\": \"%s\"}",
                    booking.id, 
                    movie != null ? movie.title : "Unknown",
                    show != null ? show.startTime.toString() : "",
                    booking.cinemaName,
                    booking.cityName,
                    booking.seatCount,
                    booking.amount,
                    booking.status,
                    booking.bookedAt.toString()));
                first = false;
            }
            sb.append("]");
            
            sendResponse(exchange, 200, sb.toString());
        }
    }
    
    static class LockSeatsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null) {
                sendResponse(exchange, 401, "{\"success\": false, \"error\": \"Authentication required\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String showId = (String) data.get("showId");
            @SuppressWarnings("unchecked")
            List<String> seatIds = (List<String>) data.get("seatIds");
            
            if (showId == null || seatIds == null || seatIds.isEmpty()) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"showId and seatIds required\"}");
                return;
            }
            
            // Try to lock seats atomically
            List<String> lockedSeats = new ArrayList<>();
            List<String> failedSeats = new ArrayList<>();
            
            synchronized (seatLocks) {
                for (String seatId : seatIds) {
                    String lockKey = showId + "_" + seatId;
                    SeatLock existingLock = seatLocks.get(lockKey);
                    
                    Seat seat = seats.get(seatId);
                    if (seat == null || !seat.showId.equals(showId)) {
                        failedSeats.add(seatId);
                        continue;
                    }
                    
                    if (seat.status.equals("BOOKED")) {
                        failedSeats.add(seatId);
                        continue;
                    }
                    
                    // Check if locked by someone else
                    if (existingLock != null && 
                        !existingLock.userId.equals(user.id) && 
                        System.currentTimeMillis() - existingLock.timestamp < LOCK_TIMEOUT_MS) {
                        failedSeats.add(seatId);
                        continue;
                    }
                    
                    // Lock the seat
                    seatLocks.put(lockKey, new SeatLock(user.id, System.currentTimeMillis()));
                    lockedSeats.add(seatId);
                }
            }
            
            if (!failedSeats.isEmpty()) {
                // Release any seats we locked
                for (String seatId : lockedSeats) {
                    seatLocks.remove(showId + "_" + seatId);
                }
                
                String response = String.format(
                    "{\"success\": false, \"error\": \"Some seats are no longer available\", \"failedSeats\": [%s]}",
                    String.join(",", failedSeats.stream().map(s -> "\"" + s + "\"").toList()));
                sendResponse(exchange, 409, response);
                return;
            }
            
            System.out.println("User " + user.name + " locked seats: " + lockedSeats);
            
            String response = String.format(
                "{\"success\": true, \"lockedSeats\": [%s], \"lockExpiry\": %d}",
                String.join(",", lockedSeats.stream().map(s -> "\"" + s + "\"").toList()),
                System.currentTimeMillis() + LOCK_TIMEOUT_MS);
            sendResponse(exchange, 200, response);
        }
    }
    
    static class ConfirmBookingHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null) {
                sendResponse(exchange, 401, "{\"success\": false, \"error\": \"Authentication required\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String showId = (String) data.get("showId");
            @SuppressWarnings("unchecked")
            List<String> seatIds = (List<String>) data.get("seatIds");
            String paymentMethod = (String) data.getOrDefault("paymentMethod", "UPI");
            
            if (showId == null || seatIds == null || seatIds.isEmpty()) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"showId and seatIds required\"}");
                return;
            }
            
            Show show = shows.get(showId);
            if (show == null) {
                sendResponse(exchange, 404, "{\"success\": false, \"error\": \"Show not found\"}");
                return;
            }
            
            // Verify all seats are locked by this user
            double totalAmount = 0;
            for (String seatId : seatIds) {
                String lockKey = showId + "_" + seatId;
                SeatLock lock = seatLocks.get(lockKey);
                
                if (lock == null || !lock.userId.equals(user.id)) {
                    sendResponse(exchange, 409, "{\"success\": false, \"error\": \"Seat lock expired. Please try again.\"}");
                    return;
                }
                
                Seat seat = seats.get(seatId);
                if (seat != null) {
                    totalAmount += seat.price;
                }
            }
            
            // Process booking
            String bookingId = generateId();
            String transactionId = "TXN" + System.currentTimeMillis();
            
            // Mark seats as booked
            for (String seatId : seatIds) {
                Seat seat = seats.get(seatId);
                if (seat != null) {
                    seat.status = "BOOKED";
                    seat.bookedBy = user.id;
                }
                // Remove lock
                seatLocks.remove(showId + "_" + seatId);
            }
            
            // Update show available seats
            show.availableSeats -= seatIds.size();
            
            // Create booking record
            String cinemaName = "Cinema";
            String cityName = "City";
            for (Cinema c : cinemas.values()) {
                if (show.screenId.toLowerCase().contains(c.id.split("_")[0].toLowerCase())) {
                    cinemaName = c.name;
                    cityName = c.city;
                    break;
                }
            }
            
            Booking booking = new Booking(
                bookingId, user.id, showId, seatIds.size(), 
                totalAmount, "CONFIRMED", cinemaName, cityName, LocalDateTime.now()
            );
            bookings.put(bookingId, booking);
            
            System.out.println("BOOKING CONFIRMED: " + user.name + " booked " + seatIds.size() + " seats for ₹" + totalAmount);
            
            String response = String.format(
                "{\"success\": true, \"bookingId\": \"%s\", \"transactionId\": \"%s\", \"amount\": %.2f, \"seatCount\": %d}",
                bookingId, transactionId, totalAmount, seatIds.size());
            sendResponse(exchange, 200, response);
        }
    }
    
    static class ReleaseSeatsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null) {
                sendResponse(exchange, 401, "{\"success\": false, \"error\": \"Authentication required\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String showId = (String) data.get("showId");
            @SuppressWarnings("unchecked")
            List<String> seatIds = (List<String>) data.get("seatIds");
            
            if (showId != null && seatIds != null) {
                for (String seatId : seatIds) {
                    String lockKey = showId + "_" + seatId;
                    SeatLock lock = seatLocks.get(lockKey);
                    if (lock != null && lock.userId.equals(user.id)) {
                        seatLocks.remove(lockKey);
                    }
                }
            }
            
            sendResponse(exchange, 200, "{\"success\": true}");
        }
    }
    
    // ==================== ADMIN HANDLERS ====================
    
    static class AdminMovieHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null || (!user.email.equals("admin@bookmyshow.com") && !user.username.equals("admin"))) {
                sendResponse(exchange, 403, "{\"success\": false, \"error\": \"Admin access required\"}");
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"success\": false, \"error\": \"Method not allowed\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String title = (String) data.get("title");
            String durationStr = (String) data.get("duration");
            String language = (String) data.getOrDefault("language", "Tamil");
            String genre = (String) data.getOrDefault("genre", "Action");
            
            if (title == null || durationStr == null) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"Title and duration required\"}");
                return;
            }
            
            int duration = Integer.parseInt(durationStr);
            String id = "m" + (movies.size() + 1);
            movies.put(id, new Movie(id, title, duration, language, genre));
            
            System.out.println("ADMIN: Added movie - " + title);
            sendResponse(exchange, 201, "{\"success\": true, \"id\": \"" + id + "\", \"message\": \"Movie added successfully\"}");
        }
    }
    
    static class AdminCityHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null || (!user.email.equals("admin@bookmyshow.com") && !user.username.equals("admin"))) {
                sendResponse(exchange, 403, "{\"success\": false, \"error\": \"Admin access required\"}");
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"success\": false, \"error\": \"Method not allowed\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String name = (String) data.get("name");
            String state = (String) data.getOrDefault("state", "Tamil Nadu");
            
            if (name == null) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"City name required\"}");
                return;
            }
            
            String id = name.toLowerCase().replaceAll("\\s+", "_");
            if (cities.containsKey(id)) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"City already exists\"}");
                return;
            }
            
            cities.put(id, new City(id, name, state));
            
            System.out.println("ADMIN: Added city - " + name);
            sendResponse(exchange, 201, "{\"success\": true, \"id\": \"" + id + "\", \"message\": \"City added successfully\"}");
        }
    }
    
    static class AdminCinemaHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null || (!user.email.equals("admin@bookmyshow.com") && !user.username.equals("admin"))) {
                sendResponse(exchange, 403, "{\"success\": false, \"error\": \"Admin access required\"}");
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"success\": false, \"error\": \"Method not allowed\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String name = (String) data.get("name");
            String city = (String) data.get("city");
            String screensStr = (String) data.getOrDefault("screens", "2");
            
            if (name == null || city == null) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"Name and city required\"}");
                return;
            }
            
            int screens = Integer.parseInt(screensStr);
            String id = name.toLowerCase().replaceAll("\\s+", "_") + "_" + city.toLowerCase();
            
            cinemas.put(id, new Cinema(id, name, city, screens));
            
            // Create shows for the new cinema for each movie
            LocalDateTime today = LocalDateTime.now().withMinute(0).withSecond(0);
            for (Movie movie : movies.values()) {
                for (int s = 1; s <= Math.min(screens, 2); s++) {
                    String showId = "s" + (shows.size() + 1);
                    String screenId = id + "_screen" + s;
                    shows.put(showId, new Show(showId, movie.id, screenId, today.plusHours(s * 3), 100));
                    generateSeatsForShow(showId, 10, 12);
                }
            }
            
            System.out.println("ADMIN: Added cinema - " + name + " in " + city);
            sendResponse(exchange, 201, "{\"success\": true, \"id\": \"" + id + "\", \"message\": \"Theatre added successfully\"}");
        }
    }
    
    static class AdminShowHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                setCORSHeaders(exchange);
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            
            User user = getSessionUser(exchange);
            if (user == null || (!user.email.equals("admin@bookmyshow.com") && !user.username.equals("admin"))) {
                sendResponse(exchange, 403, "{\"success\": false, \"error\": \"Admin access required\"}");
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"success\": false, \"error\": \"Method not allowed\"}");
                return;
            }
            
            String body = readRequestBody(exchange);
            Map<String, Object> data = parseJSON(body);
            
            String movieId = (String) data.get("movieId");
            String cinemaId = (String) data.get("cinemaId");
            String screenNum = (String) data.getOrDefault("screen", "1");
            
            if (movieId == null || cinemaId == null) {
                sendResponse(exchange, 400, "{\"success\": false, \"error\": \"Movie ID and Cinema ID required\"}");
                return;
            }
            
            String showId = "s" + (shows.size() + 1);
            String screenId = cinemaId + "_screen" + screenNum;
            LocalDateTime showTime = LocalDateTime.now().plusHours(2).withMinute(0).withSecond(0);
            
            shows.put(showId, new Show(showId, movieId, screenId, showTime, 100));
            generateSeatsForShow(showId, 10, 12);
            
            System.out.println("ADMIN: Added show for movie " + movieId + " at " + cinemaId);
            sendResponse(exchange, 201, "{\"success\": true, \"id\": \"" + showId + "\", \"message\": \"Show added successfully\"}");
        }
    }
    
    // ==================== DATA CLASSES ====================
    
    static class User {
        String id, username, passwordHash, name, email, phone;
        User(String id, String username, String passwordHash, String name, String email, String phone) {
            this.id = id; this.username = username; this.passwordHash = passwordHash;
            this.name = name; this.email = email; this.phone = phone;
        }
    }
    
    static class Session {
        String id, userId;
        long timestamp;
        Session(String id, String userId, long timestamp) {
            this.id = id; this.userId = userId; this.timestamp = timestamp;
        }
        boolean isExpired() {
            return System.currentTimeMillis() - timestamp > 24 * 60 * 60 * 1000; // 24 hours
        }
    }
    
    static class City {
        String id, name, state;
        City(String id, String name, String state) {
            this.id = id; this.name = name; this.state = state;
        }
    }
    
    static class Cinema {
        String id, name, city;
        int screens;
        Cinema(String id, String name, String city, int screens) {
            this.id = id; this.name = name; this.city = city; this.screens = screens;
        }
    }
    
    static class Movie {
        String id, title, language, genre;
        int duration;
        Movie(String id, String title, int duration, String language, String genre) {
            this.id = id; this.title = title; this.duration = duration;
            this.language = language; this.genre = genre;
        }
    }
    
    static class Show {
        String id, movieId, screenId;
        LocalDateTime startTime;
        int availableSeats;
        Show(String id, String movieId, String screenId, LocalDateTime startTime, int availableSeats) {
            this.id = id; this.movieId = movieId; this.screenId = screenId;
            this.startTime = startTime; this.availableSeats = availableSeats;
        }
    }
    
    static class Seat {
        String id, showId, type;
        int row, col;
        double price;
        String status = "AVAILABLE";
        String bookedBy = null;
        Seat(String id, String showId, int row, int col, String type, double price) {
            this.id = id; this.showId = showId; this.row = row; this.col = col;
            this.type = type; this.price = price;
        }
    }
    
    static class Booking {
        String id, userId, showId, status, cinemaName, cityName;
        int seatCount;
        double amount;
        LocalDateTime bookedAt;
        Booking(String id, String userId, String showId, int seatCount, double amount, 
                String status, String cinemaName, String cityName, LocalDateTime bookedAt) {
            this.id = id; this.userId = userId; this.showId = showId;
            this.seatCount = seatCount; this.amount = amount; this.status = status;
            this.cinemaName = cinemaName; this.cityName = cityName; this.bookedAt = bookedAt;
        }
    }
    
    static class SeatLock {
        String userId;
        long timestamp;
        SeatLock(String userId, long timestamp) {
            this.userId = userId; this.timestamp = timestamp;
        }
    }
    
    // ==================== SAMPLE DATA ====================
    
    private static void initializeSampleData() {
        // Users
        users.put("admin", new User(generateId(), "admin", hashPassword("admin123"), "Admin User", "admin@bookmyshow.com", "9876543210"));
        users.put("rajesh", new User(generateId(), "rajesh", hashPassword("password123"), "Rajesh Kumar", "rajesh@email.com", "9876543211"));
        users.put("priya", new User(generateId(), "priya", hashPassword("password123"), "Priya Sharma", "priya@email.com", "9876543212"));
        users.put("demo", new User(generateId(), "demo", hashPassword("demo"), "Demo User", "demo@email.com", "9876543213"));
        
        // Cities
        cities.put("coimbatore", new City("coimbatore", "Coimbatore", "Tamil Nadu"));
        cities.put("chennai", new City("chennai", "Chennai", "Tamil Nadu"));
        cities.put("salem", new City("salem", "Salem", "Tamil Nadu"));
        cities.put("namakkal", new City("namakkal", "Namakkal", "Tamil Nadu"));
        cities.put("rasipuram", new City("rasipuram", "Rasipuram", "Tamil Nadu"));
        cities.put("pollachi", new City("pollachi", "Pollachi", "Tamil Nadu"));
        
        // Cinemas
        cinemas.put("pvr_coimbatore", new Cinema("pvr_coimbatore", "PVR Cinemas - Fun Mall", "Coimbatore", 4));
        cinemas.put("inox_coimbatore", new Cinema("inox_coimbatore", "INOX - Brookefields Mall", "Coimbatore", 3));
        cinemas.put("sathyam_chennai", new Cinema("sathyam_chennai", "Sathyam Cinemas", "Chennai", 5));
        cinemas.put("devi_chennai", new Cinema("devi_chennai", "Devi Cineplex", "Chennai", 4));
        cinemas.put("sangam_salem", new Cinema("sangam_salem", "Sangam Theatre", "Salem", 2));
        cinemas.put("sri_namakkal", new Cinema("sri_namakkal", "Sri Theatre", "Namakkal", 2));
        cinemas.put("kathir_rasipuram", new Cinema("kathir_rasipuram", "Kathir Theatre", "Rasipuram", 1));
        cinemas.put("vetri_pollachi", new Cinema("vetri_pollachi", "Vetri Theatre", "Pollachi", 2));
        
        // Movies
        movies.put("m1", new Movie("m1", "Leo", 178, "Tamil", "Action"));
        movies.put("m2", new Movie("m2", "Jailer", 168, "Tamil", "Action"));
        movies.put("m3", new Movie("m3", "Ponniyin Selvan 2", 164, "Tamil", "Historical"));
        movies.put("m4", new Movie("m4", "Vikram", 174, "Tamil", "Action"));
        movies.put("m5", new Movie("m5", "Varisu", 178, "Tamil", "Drama"));
        movies.put("m6", new Movie("m6", "Indian 2", 180, "Tamil", "Action"));
        
        // Shows for today and tomorrow
        LocalDateTime today = LocalDateTime.now().withHour(10).withMinute(0).withSecond(0);
        
        // PVR Coimbatore shows
        shows.put("s1", new Show("s1", "m1", "pvr_coimbatore_screen1", today.plusHours(0), 100));
        shows.put("s2", new Show("s2", "m1", "pvr_coimbatore_screen1", today.plusHours(4), 100));
        shows.put("s3", new Show("s3", "m2", "pvr_coimbatore_screen2", today.plusHours(1), 100));
        shows.put("s4", new Show("s4", "m3", "pvr_coimbatore_screen3", today.plusHours(2), 100));
        
        // INOX Coimbatore shows
        shows.put("s5", new Show("s5", "m1", "inox_coimbatore_screen1", today.plusHours(3), 100));
        shows.put("s6", new Show("s6", "m4", "inox_coimbatore_screen2", today.plusHours(1), 100));
        
        // Sathyam Chennai shows
        shows.put("s7", new Show("s7", "m1", "sathyam_chennai_screen1", today.plusHours(2), 150));
        shows.put("s8", new Show("s8", "m2", "sathyam_chennai_screen2", today.plusHours(1), 150));
        shows.put("s9", new Show("s9", "m5", "sathyam_chennai_screen3", today.plusHours(4), 150));
        
        // Devi Chennai shows
        shows.put("s10", new Show("s10", "m3", "devi_chennai_screen1", today.plusHours(0), 120));
        shows.put("s11", new Show("s11", "m6", "devi_chennai_screen2", today.plusHours(3), 120));
        
        // Salem, Namakkal, Rasipuram, Pollachi shows
        shows.put("s12", new Show("s12", "m1", "sangam_salem_screen1", today.plusHours(1), 80));
        shows.put("s13", new Show("s13", "m2", "sangam_salem_screen2", today.plusHours(3), 80));
        shows.put("s14", new Show("s14", "m1", "sri_namakkal_screen1", today.plusHours(2), 60));
        shows.put("s15", new Show("s15", "m4", "kathir_rasipuram_screen1", today.plusHours(4), 50));
        shows.put("s16", new Show("s16", "m3", "vetri_pollachi_screen1", today.plusHours(1), 70));
        
        // Generate seats for each show
        for (Show show : shows.values()) {
            generateSeatsForShow(show.id, 10, 12); // 10 rows, 12 columns = 120 seats
        }
        
        System.out.println("\nSample data initialized:");
        System.out.println("  - " + users.size() + " users");
        System.out.println("  - " + cities.size() + " cities");
        System.out.println("  - " + cinemas.size() + " cinemas");
        System.out.println("  - " + movies.size() + " movies");
        System.out.println("  - " + shows.size() + " shows");
        System.out.println("  - " + seats.size() + " seats");
    }
    
    private static void generateSeatsForShow(String showId, int rows, int cols) {
        for (int row = 1; row <= rows; row++) {
            for (int col = 1; col <= cols; col++) {
                String seatId = showId + "_R" + row + "C" + col;
                String type;
                double price;
                
                if (row <= 2) {
                    type = "RECLINER";
                    price = 120.0;
                } else if (row <= 5) {
                    type = "PREMIUM";
                    price = 80.0;
                } else {
                    type = "REGULAR";
                    price = 60.0;
                }
                
                seats.put(seatId, new Seat(seatId, showId, row, col, type, price));
            }
        }
    }
}
