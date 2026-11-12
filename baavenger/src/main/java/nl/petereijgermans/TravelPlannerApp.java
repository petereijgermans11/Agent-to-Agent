package nl.petereijgermans;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class TravelPlannerApp {

    public static void main(String[] args) throws IOException {
        int port = 8090;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        // Use thread pool so SSE streams don't block each other
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", new FrontendHandler());
        server.createContext("/api/travel-plan/stream", new StreamHandler());
        server.start();
        System.out.println("Travel Planner UI running on http://localhost:" + port);
    }

    // ── HTTP Handlers ────────────────────────────────────────────────────────

    static class FrontendHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            byte[] html = readResource("/frontend/index.html");
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, html.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(html); }
        }
    }

    static class StreamHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.sendResponseHeaders(200, 0);

            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
            String request = params.getOrDefault("request", "Plan a 4-day trip to Lisbon");

            try (OutputStream os = exchange.getResponseBody()) {
                PlannerEngine engine = new PlannerEngine();
                TravelPlanResult result = engine.run(request, evt -> writeSse(os, "step", evt.toJson()));
                writeSse(os, "final", result.toJson());
                writeSse(os, "done", "{\"status\":\"ok\"}");
            } catch (Exception e) {
                // stream already open — send error event
            }
        }
    }

    // ── Ollama LLM Client ─────────────────────────────────────────────────────

    static class OllamaClient {
        private static final String OLLAMA_URL = "http://localhost:11434/api/chat";
        private static final String MODEL = "granite4:latest";
        private final HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();

        /** Call Ollama with a system + user message; returns the assistant text. */
        String chat(String systemPrompt, String userMessage) {
            String body = "{"
                    + "\"model\":\"" + MODEL + "\","
                    + "\"stream\":false,"
                    + "\"messages\":["
                    + "{\"role\":\"system\",\"content\":\"" + escapeJson(systemPrompt) + "\"},"
                    + "{\"role\":\"user\",\"content\":\"" + escapeJson(userMessage) + "\"}"
                    + "]}";
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(OLLAMA_URL))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .timeout(Duration.ofSeconds(180))
                        .build();
                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                return extractContent(resp.body());
            } catch (Exception e) {
                return "[Ollama unavailable: " + e.getMessage() + "]";
            }
        }

        /** Extract "content" field from {"message":{"content":"..."}} */
        private String extractContent(String json) {
            int idx = json.indexOf("\"content\":\"");
            if (idx < 0) return json;
            int start = idx + 11;
            StringBuilder sb = new StringBuilder();
            boolean escaped = false;
            for (int i = start; i < json.length(); i++) {
                char c = json.charAt(i);
                if (escaped) {
                    switch (c) {
                        case 'n' -> sb.append('\n');
                        case 't' -> sb.append('\t');
                        case 'r' -> {}
                        default  -> sb.append(c);
                    }
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    break;
                } else {
                    sb.append(c);
                }
            }
            return sb.toString().trim();
        }
    }

    // ── Planner Engine (chained LLM agents) ───────────────────────────────────

    interface StepListener {
        void onStep(StepEvent event) throws IOException;
    }

    static class PlannerEngine {
        private final OllamaClient llm = new OllamaClient();

        TravelPlanResult run(String userRequest, StepListener listener) throws Exception {
            String today = LocalDate.now().toString();

            // ── Agent 1: TripPlanner ──────────────────────────────────────────
            emit(listener, "TripPlanner", "running", "Parsing travel requirements...", "");
            String requirements = llm.chat(
                    """
                    You are TripPlanner, a travel requirements analyst.
                    Extract from the user request: destination city, budget in EUR, number of days,
                    departure month, and all preferences (food, events, music, cinema, etc.).
                    Format your answer as a short structured summary of max 5 lines.
                    Be very specific — use the EXACT city mentioned.
                    """,
                    "Today is " + today + ". User request: " + userRequest
            );
            emit(listener, "TripPlanner", "done", requirements, requirements);

            // ── Agent 2: FlightAgent ──────────────────────────────────────────
            emit(listener, "FlightAgent", "running", "Searching flights...", "");
            String flightPlan = llm.chat(
                    """
                    You are FlightAgent, a flight search specialist.
                    Departing from Amsterdam (AMS). Suggest 3 realistic flight options to the destination.
                    Use real airline names (KLM, Delta, United, Air France, etc.) with realistic prices,
                    flight numbers, departure and arrival times for the requested month.
                    Then clearly state which flight you recommend and why.
                    Max 8 lines.
                    """,
                    "Travel requirements:\n" + requirements + "\n\nOriginal request: " + userRequest
            );
            emit(listener, "FlightAgent", "done", flightPlan, flightPlan);

            // ── Agent 3: HotelAgent ───────────────────────────────────────────
            emit(listener, "HotelAgent", "running", "Finding hotels...", "");
            String hotelPlan = llm.chat(
                    """
                    You are HotelAgent, a hotel search specialist.
                    Suggest 3 realistic hotels near the conference/city center of the destination.
                    Use realistic hotel names, prices per night in EUR, rating (out of 5),
                    and proximity to the city center or conference venue.
                    Consider the flight arrival time and recommend the best option.
                    Max 8 lines.
                    """,
                    "Travel requirements:\n" + requirements
                            + "\n\nFlight selected:\n" + flightPlan
                            + "\n\nOriginal request: " + userRequest
            );
            emit(listener, "HotelAgent", "done", hotelPlan, hotelPlan);

            // ── Agent 4: EventAgent ───────────────────────────────────────────
            emit(listener, "EventAgent", "running", "Finding events and activities...", "");
            String eventPlan = llm.chat(
                    """
                    You are EventAgent, an entertainment and local experiences specialist.
                    Based on the destination and user preferences, suggest specific real venues,
                    restaurants, concerts, cinemas, and food experiences.
                    Include realistic names, neighbourhoods, times and estimated prices in USD/EUR.
                    Cover ALL preferences mentioned by the user.
                    Max 10 lines.
                    """,
                    "Travel requirements:\n" + requirements
                            + "\n\nOriginal request: " + userRequest
            );
            emit(listener, "EventAgent", "done", eventPlan, eventPlan);

            // ── Agent 5: ItineraryAgent ───────────────────────────────────────
            emit(listener, "ItineraryAgent", "running", "Building day-by-day itinerary...", "");
            String itinerary = llm.chat(
                    """
                    You are ItineraryAgent, a travel schedule coordinator.
                    Build a detailed day-by-day itinerary combining flight, hotel check-in,
                    conference schedule, and all chosen events. Include timing and travel buffers.
                    At the end, calculate the estimated total trip cost in EUR
                    (flights + hotel nights + events).
                    Use clear Day 1 / Day 2 / Day 3 / Day 4 headings.
                    Max 15 lines.
                    """,
                    "Requirements:\n" + requirements
                            + "\n\nFlight plan:\n" + flightPlan
                            + "\n\nHotel plan:\n" + hotelPlan
                            + "\n\nEvents:\n" + eventPlan
                            + "\n\nOriginal request: " + userRequest
            );
            emit(listener, "ItineraryAgent", "done", itinerary, itinerary);

            // ── Agent 6: BookingGuardian ──────────────────────────────────────
            emit(listener, "BookingGuardian", "running", "Validating budget and constraints...", "");
            String guardianResponse = llm.chat(
                    """
                    You are BookingGuardian, a travel plan validator.
                    Review the itinerary against the budget.
                    State clearly: APPROVED or NEEDS REVIEW.
                    If NEEDS REVIEW: suggest concrete alternatives to reduce cost.
                    If APPROVED: confirm the plan and give 2 practical travel tips.
                    Max 8 lines.
                    """,
                    "Budget and requirements:\n" + requirements
                            + "\n\nFull itinerary:\n" + itinerary
            );
            boolean approved = guardianResponse.toUpperCase().contains("APPROVED");
            emit(listener, "BookingGuardian",
                    approved ? "approved" : "needs_review",
                    guardianResponse, guardianResponse);

            return new TravelPlanResult(userRequest, requirements, flightPlan,
                    hotelPlan, eventPlan, itinerary, guardianResponse, approved);
        }

        private void emit(StepListener l, String agent, String status,
                          String short_msg, String fullResponse) throws IOException {
            if (l != null) l.onStep(new StepEvent(agent, status, short_msg, fullResponse));
        }
    }

    // ── Data classes ─────────────────────────────────────────────────────────

    static class StepEvent {
        final String agent;
        final String status;
        final String message;
        final String response;   // full LLM response shown in UI

        StepEvent(String agent, String status, String message, String response) {
            this.agent = agent;
            this.status = status;
            this.message = message;
            this.response = response;
        }

        String toJson() {
            return "{"
                    + "\"agent\":\"" + escapeJson(agent) + "\","
                    + "\"status\":\"" + escapeJson(status) + "\","
                    + "\"message\":\"" + escapeJson(message) + "\","
                    + "\"response\":\"" + escapeJson(response) + "\""
                    + "}";
        }
    }

    static class TravelPlanResult {
        final String request;
        final String requirements;
        final String flightPlan;
        final String hotelPlan;
        final String eventPlan;
        final String itinerary;
        final String guardianResponse;
        final boolean approved;

        TravelPlanResult(String request, String requirements, String flightPlan,
                         String hotelPlan, String eventPlan, String itinerary,
                         String guardianResponse, boolean approved) {
            this.request = request;
            this.requirements = requirements;
            this.flightPlan = flightPlan;
            this.hotelPlan = hotelPlan;
            this.eventPlan = eventPlan;
            this.itinerary = itinerary;
            this.guardianResponse = guardianResponse;
            this.approved = approved;
        }

        String toJson() {
            return "{"
                    + "\"request\":\"" + escapeJson(request) + "\","
                    + "\"requirements\":\"" + escapeJson(requirements) + "\","
                    + "\"flightPlan\":\"" + escapeJson(flightPlan) + "\","
                    + "\"hotelPlan\":\"" + escapeJson(hotelPlan) + "\","
                    + "\"eventPlan\":\"" + escapeJson(eventPlan) + "\","
                    + "\"itinerary\":\"" + escapeJson(itinerary) + "\","
                    + "\"guardianResponse\":\"" + escapeJson(guardianResponse) + "\","
                    + "\"approved\":" + approved
                    + "}";
        }
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private static void writeSse(OutputStream os, String event, String data) throws IOException {
        String payload = "event: " + event + "\ndata: " + data + "\n\n";
        os.write(payload.getBytes(StandardCharsets.UTF_8));
        os.flush();
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new LinkedHashMap<>();
        if (query == null || query.isBlank()) return map;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            map.put(urlDecode(kv[0]), kv.length > 1 ? urlDecode(kv[1]) : "");
        }
        return map;
    }

    private static String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static byte[] readResource(String path) throws IOException {
        try (InputStream in = TravelPlannerApp.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("Resource not found: " + path);
            return in.readAllBytes();
        }
    }

    private static String escapeJson(String input) {
        if (input == null) return "";
        return input
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
