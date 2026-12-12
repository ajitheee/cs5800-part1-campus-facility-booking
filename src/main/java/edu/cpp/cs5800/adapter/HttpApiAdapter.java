package edu.cpp.cs5800.adapter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import edu.cpp.cs5800.application.BookingSystem;
import edu.cpp.cs5800.domain.Booking;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.NoSuchElementException;

public final class HttpApiAdapter {
    private static final int MAX_BODY_BYTES = 16 * 1024;
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final BookingSystem system;

    public HttpApiAdapter(BookingSystem system) {
        this.system = system;
    }

    public HttpServer start(int port) throws IOException {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", this::handle);
        server.start();
        return server;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                String path = exchange.getRequestURI().getPath();
                switch (path) {
                    case "/" -> home(exchange);
                    case "/health" -> get(exchange, Map.of("status", "UP"));
                    case "/facilities" -> get(exchange, system.facilities());
                    case "/bookings" -> collection(exchange);
                    default -> bookingOrNotFound(exchange, path);
                }
            } catch (JsonParseException e) {
                error(exchange, 400, "Expected a valid JSON object");
            } catch (DateTimeParseException e) {
                error(exchange, 400, "Use ISO local date and time for start and end");
            } catch (IllegalArgumentException e) {
                error(exchange, 400, e.getMessage());
            } catch (NoSuchElementException e) {
                error(exchange, 404, e.getMessage());
            } catch (IllegalStateException e) {
                error(exchange, 409, e.getMessage());
            }
        }
    }

    private static void home(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equals("GET")) {
            methodNotAllowed(exchange, "GET");
            return;
        }
        try (var page = HttpApiAdapter.class.getResourceAsStream("/booking.html")) {
            if (page == null) {
                error(exchange, 500, "Booking page is unavailable");
                return;
            }
            byte[] bytes = page.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private void get(HttpExchange exchange, Object data) throws IOException {
        if (exchange.getRequestMethod().equals("GET")) {
            send(exchange, 200, data);
        } else {
            methodNotAllowed(exchange, "GET");
        }
    }

    private void collection(HttpExchange exchange) throws IOException {
        switch (exchange.getRequestMethod()) {
            case "GET" -> send(exchange, 200, system.bookings().stream().map(BookingResponse::from).toList());
            case "POST" -> create(exchange);
            default -> methodNotAllowed(exchange, "GET, POST");
        }
    }

    private void bookingOrNotFound(HttpExchange exchange, String path) throws IOException {
        String prefix = "/bookings/";
        if (!path.startsWith(prefix) || path.length() == prefix.length()
                || path.indexOf('/', prefix.length()) >= 0) {
            error(exchange, 404, "Route not found");
            return;
        }
        if (!exchange.getRequestMethod().equals("DELETE")) {
            methodNotAllowed(exchange, "DELETE");
            return;
        }
        send(exchange, 200, BookingResponse.from(system.cancelBooking(path.substring(prefix.length()))));
    }

    private void create(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.split(";", 2)[0].trim().equalsIgnoreCase("application/json")) {
            error(exchange, 415, "Use Content-Type application/json");
            return;
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            error(exchange, 413, "Booking requests are limited to 16 KiB");
            return;
        }
        var input = JSON.fromJson(new String(body, StandardCharsets.UTF_8), JsonObject.class);
        if (input == null) {
            throw new JsonParseException("Missing object");
        }
        Booking booking = system.createBooking(
                field(input, "facilityId"), field(input, "userId"),
                LocalDateTime.parse(field(input, "start")), LocalDateTime.parse(field(input, "end")),
                field(input, "purpose"));
        send(exchange, 201, BookingResponse.from(booking));
    }

    private static String field(JsonObject input, String key) {
        var value = input.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank()) {
            throw new IllegalArgumentException(key + " must be a non-blank string");
        }
        return value.getAsString();
    }

    private static void methodNotAllowed(HttpExchange exchange, String allowed) throws IOException {
        exchange.getResponseHeaders().set("Allow", allowed);
        error(exchange, 405, "Method not allowed");
    }

    private static void error(HttpExchange exchange, int status, String message) throws IOException {
        send(exchange, status, Map.of("error", message));
    }

    private static void send(HttpExchange exchange, int status, Object data) throws IOException {
        byte[] bytes = JSON.toJson(data).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, exchange.getRequestMethod().equals("HEAD") ? -1 : bytes.length);
        if (!exchange.getRequestMethod().equals("HEAD")) {
            exchange.getResponseBody().write(bytes);
        }
    }

    private record BookingResponse(String id, String facilityId, String userId, String start,
                                   String end, String status, String purpose) {
        static BookingResponse from(Booking booking) {
            return new BookingResponse(booking.id(), booking.facilityId(), booking.userId(),
                    booking.start().toString(), booking.end().toString(), booking.status().name(),
                    booking.purpose());
        }
    }
}
