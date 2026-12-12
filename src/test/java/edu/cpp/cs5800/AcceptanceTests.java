package edu.cpp.cs5800;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import edu.cpp.cs5800.adapter.HttpApiAdapter;
import edu.cpp.cs5800.application.BookingSystem;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AcceptanceTests {
    private static final Gson JSON = new Gson();
    private HttpServer server;
    private BookingSystem system;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void startServer() throws Exception {
        system = BookingSystem.inMemory();
        server = new HttpApiAdapter(system).start(0);
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
        client.close();
    }

    @Test
    void discoversFacilitiesFromRunningSystem() throws Exception {
        var health = request("GET", "/health", null);
        assertEquals(200, health.statusCode());
        assertEquals("UP", field(health, "status"));
        var facilities = request("GET", "/facilities", null);
        assertEquals(200, facilities.statusCode());
        var catalog = JsonParser.parseString(facilities.body()).getAsJsonArray();
        assertEquals(3, catalog.size());
        assertEquals("LIB-101", catalog.get(2).getAsJsonObject().get("id").getAsString());
    }

    @Test
    void booksRejectsOverlapCancelsAndRebooks() throws Exception {
        String purpose = "Study \"group\"\nProject";
        String body = booking("LIB-101", "2030-04-10T11:00", purpose);
        var created = request("POST", "/bookings", body);
        assertEquals(201, created.statusCode());
        assertEquals("CONFIRMED", field(created, "status"));
        assertEquals(purpose, field(created, "purpose"));
        String id = field(created, "id");
        assertEquals(409, request("POST", "/bookings", body).statusCode());
        var cancelled = request("DELETE", "/bookings/" + id, null);
        assertEquals(200, cancelled.statusCode());
        assertEquals("CANCELLED", field(cancelled, "status"));
        assertEquals(409, request("DELETE", "/bookings/" + id, null).statusCode());
        assertEquals(201, request("POST", "/bookings", body).statusCode());
        var listing = request("GET", "/bookings", null);
        assertEquals(200, listing.statusCode());
        assertEquals(2, JsonParser.parseString(listing.body()).getAsJsonArray().size());
        assertEquals(java.util.List.of("CREATED:" + id, "CANCELLED:" + id),
                system.auditEntries().subList(0, 2));
        assertEquals(3, system.notificationEntries().size());
    }

    @Test
    void rejectsMalformedRequestsAndDistinguishesMissingResources() throws Exception {
        assertEquals(400, request("POST", "/bookings", "{broken}").statusCode());
        assertEquals(400, request("POST", "/bookings", "[]").statusCode());
        assertEquals(400, request("POST", "/bookings", booking("LIB-101", "2030-04-10T22:01", "Study")).statusCode());
        assertEquals(404, request("POST", "/bookings", booking("UNKNOWN", "2030-04-10T11:00", "Study")).statusCode());
        assertEquals(404, request("DELETE", "/bookings/missing", null).statusCode());
        assertEquals(404, request("GET", "/facilities-extra", null).statusCode());
        var unsupported = request("PUT", "/bookings", "{}");
        assertEquals(405, unsupported.statusCode());
        assertEquals("GET, POST", unsupported.headers().firstValue("Allow").orElseThrow());
        assertEquals(413, request("POST", "/bookings", " ".repeat(16 * 1024 + 1)).statusCode());
        assertEquals(415, request("POST", "/bookings", null).statusCode());
        assertTrue(system.auditEntries().isEmpty());
    }

    @Test
    void servesTheBookingPage() throws Exception {
        var page = request("GET", "/", null);
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElseThrow().startsWith("text/html"));
        assertTrue(page.body().contains("Reserve a facility"));
        assertTrue(page.body().contains("Booking schedule"));
    }

    @Test
    void limitsOnlyLibraryStudyRoomBookingsPerStudentAndDay() throws Exception {
        assertEquals(409, reserve("LIB-101", "student", "2030-04-10", "08:00", "11:01").statusCode());
        var first = reserve("LIB-101", "student", "2030-04-10", "08:00", "10:00");
        assertEquals(201, first.statusCode());
        assertEquals(201, reserve("GYM-201", "student", "2030-04-10", "08:00", "15:00").statusCode());
        assertEquals(201, reserve("LAB-301", "student", "2030-04-10", "08:00", "16:00").statusCode());
        assertEquals(201, reserve("LIB-101", "student", "2030-04-10", "13:00", "14:00").statusCode());
        var overLimit = reserve("LIB-101", " STUDENT ", "2030-04-10", "15:00", "15:01");
        assertEquals(409, overLimit.statusCode());
        assertTrue(field(overLimit, "error").contains("3 hours per day"));
        assertEquals(201, reserve("LIB-101", "other", "2030-04-10", "15:00", "18:00").statusCode());
        assertEquals(201, reserve("LIB-101", "student", "2030-04-11", "15:00", "18:00").statusCode());
        assertEquals(200, request("DELETE", "/bookings/" + field(first, "id"), null).statusCode());
        assertEquals(201, reserve("LIB-101", "student", "2030-04-10", "18:00", "20:00").statusCode());
    }

    private HttpResponse<String> reserve(String facility, String student, String day,
                                         String start, String end) throws Exception {
        return request("POST", "/bookings", JSON.toJson(Map.of(
                "facilityId", facility, "userId", student, "purpose", "Study",
                "start", day + "T" + start, "end", day + "T" + end)));
    }

    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path))
                .timeout(Duration.ofSeconds(5));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return client.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String booking(String facility, String end, String purpose) {
        return JSON.toJson(Map.of("facilityId", facility, "userId", "student", "start",
                "2030-04-10T10:00", "end", end, "purpose", purpose));
    }

    private static String field(HttpResponse<String> response, String field) {
        return JsonParser.parseString(response.body()).getAsJsonObject().get(field).getAsString();
    }
}
