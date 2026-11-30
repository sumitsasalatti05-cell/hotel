import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

class Room {
    int number;
    String type;
    int price;
    boolean occupied;
    String guest;

    Room(int number, String type, int price) {
        this.number = number;
        this.type = type;
        this.price = price;
        this.occupied = false;
        this.guest = "";
    }
}

public class HotelManagementSystem {
    static ArrayList<Room> rooms = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", exchange -> {
            byte[] page = Files.readAllBytes(Path.of("index.html"));
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, page.length);
            exchange.getResponseBody().write(page);
            exchange.close();
        });

        server.createContext("/api/rooms", exchange -> {
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, roomsToJson());
            } else if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                Map<String, String> data = readForm(exchange);
                try {
                    int number = Integer.parseInt(data.getOrDefault("number", ""));
                    String type = data.getOrDefault("type", "").trim();
                    int price = Integer.parseInt(data.getOrDefault("price", ""));

                    if (type.isEmpty()) {
                        sendJson(exchange, "{\"success\":false,\"message\":\"Select a room type.\"}");
                    } else if (price <= 0) {
                        sendJson(exchange, "{\"success\":false,\"message\":\"Price must be greater than 0.\"}");
                    } else if (findRoom(number) != null) {
                        sendJson(exchange, "{\"success\":false,\"message\":\"Room number already exists.\"}");
                    } else {
                        rooms.add(new Room(number, type, price));
                        sendJson(exchange, "{\"success\":true,\"message\":\"Room added successfully.\"}");
                    }
                } catch (NumberFormatException e) {
                    sendJson(exchange, "{\"success\":false,\"message\":\"Enter a valid room number and price.\"}");
                }
            } else if ("DELETE".equalsIgnoreCase(exchange.getRequestMethod())) {
                Map<String, String> params = queryParams(exchange);
                try {
                    int number = Integer.parseInt(params.getOrDefault("id", ""));
                    Room room = findRoom(number);
                    if (room == null) {
                        sendJson(exchange, "{\"success\":false,\"message\":\"Room not found.\"}");
                    } else if (room.occupied) {
                        sendJson(exchange, "{\"success\":false,\"message\":\"Check-out the guest before deleting this room.\"}");
                    } else {
                        rooms.remove(room);
                        sendJson(exchange, "{\"success\":true,\"message\":\"Room deleted.\"}");
                    }
                } catch (NumberFormatException e) {
                    sendJson(exchange, "{\"success\":false,\"message\":\"Invalid room number.\"}");
                }
            } else {
                sendJson(exchange, "{\"success\":false,\"message\":\"Method not allowed.\"}");
            }
        });

        server.createContext("/api/checkin", exchange -> updateStatus(exchange, true));
        server.createContext("/api/checkout", exchange -> updateStatus(exchange, false));

        server.setExecutor(null);
        server.start();
        System.out.println("Hotel website running at http://localhost:8080");
    }

    static void updateStatus(HttpExchange exchange, boolean checkIn) throws IOException {
        Map<String, String> params = queryParams(exchange);
        try {
            int number = Integer.parseInt(params.getOrDefault("id", ""));
            String guest = params.getOrDefault("guest", "").trim();
            Room room = findRoom(number);

            if (room == null) {
                sendJson(exchange, "{\"success\":false,\"message\":\"Room not found.\"}");
            } else if (checkIn && room.occupied) {
                sendJson(exchange, "{\"success\":false,\"message\":\"Room is already occupied.\"}");
            } else if (checkIn && guest.isEmpty()) {
                sendJson(exchange, "{\"success\":false,\"message\":\"Enter guest name.\"}");
            } else if (!checkIn && !room.occupied) {
                sendJson(exchange, "{\"success\":false,\"message\":\"Room is not occupied.\"}");
            } else {
                room.occupied = checkIn;
                room.guest = checkIn ? guest : "";
                sendJson(exchange, "{\"success\":true,\"message\":\"Guest " +
                        (checkIn ? "checked in" : "checked out") + " successfully.\"}");
            }
        } catch (NumberFormatException e) {
            sendJson(exchange, "{\"success\":false,\"message\":\"Invalid room number.\"}");
        }
    }

    static Room findRoom(int number) {
        for (Room r : rooms) {
            if (r.number == number) return r;
        }
        return null;
    }

    static String roomsToJson() {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < rooms.size(); i++) {
            Room r = rooms.get(i);
            if (i > 0) json.append(",");
            json.append("{\"number\":").append(r.number)
                .append(",\"type\":\"").append(escape(r.type))
                .append("\",\"price\":").append(r.price)
                .append(",\"guest\":\"").append(escape(r.guest))
                .append("\",\"occupied\":").append(r.occupied).append("}");
        }
        return json.append("]").toString();
    }

    static String escape(String value) {
        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }

    static Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parseParams(body);
    }

    static Map<String, String> queryParams(HttpExchange exchange) {
        return parseParams(exchange.getRequestURI().getRawQuery());
    }

    static Map<String, String> parseParams(String raw) {
        Map<String, String> result = new HashMap<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String pair : raw.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length > 1
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            result.put(key, value);
        }
        return result;
    }

    static void sendJson(HttpExchange exchange, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
