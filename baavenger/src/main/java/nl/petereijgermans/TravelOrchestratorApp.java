package nl.petereijgermans;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.agentic.Agent;
import dev.langchain4j.agentic.AgenticServices;
import dev.langchain4j.service.V;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class TravelOrchestratorApp {

    private static final String RESEARCH_URL = "http://localhost:8082";
    private static final String EXPERIENCE_URL = "http://localhost:8083";
    private static final String GUARDIAN_URL = "http://localhost:8084";

    public static void main(String[] args) throws IOException {
        int port = 8090;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", new FrontendHandler());
        server.createContext("/api/travel-plan/stream", new StreamHandler());
        server.start();
        System.out.println("Travel Planner UI running on http://localhost:" + port);
    }

    static class FrontendHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            byte[] html = readResource("/frontend/index.html");
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, html.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(html);
            }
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

            OutputStream os = exchange.getResponseBody();
            try {
                PlannerEngine engine = new PlannerEngine();
                TravelPlanResult result = engine.run(request, evt -> writeSse(os, "step", evt.toJson()));
                writeSse(os, "final", result.toJson());
                writeSse(os, "done", "{\"status\":\"ok\"}");
            } catch (Exception e) {
                writeSseSafe(os, e);
            } finally {
                os.close();
            }
        }
    }

    static class PlannerEngine {

        TravelPlanResult run(String userRequest, StepListener listener) throws Exception {
            String research;
            emit(listener, "TravelResearch", RESEARCH_URL, "discovering", "Fetching agent card from " + RESEARCH_URL, "");
            try {
                var researchAgent = AgenticServices
                        .a2aBuilder(RESEARCH_URL, TravelResearch.class)
                        .inputKeys("request")
                        .outputKey("research")
                        .build();
                emit(listener, "TravelResearch", RESEARCH_URL, "running", "Researching requirements, flights and hotels...", "");
                research = researchAgent.researchTrip(userRequest);
                if (research == null || research.isBlank()) {
                    research = buildFallbackResearch(userRequest);
                    emit(listener, "TravelResearch", RESEARCH_URL, "needs_review",
                            "TravelResearch returned empty output, using fallback research.",
                            research);
                } else {
                    emit(listener, "TravelResearch", RESEARCH_URL, "done", research, research);
                }
            } catch (Exception e) {
                research = buildFallbackResearch(userRequest);
                emit(listener, "TravelResearch", RESEARCH_URL, "needs_review",
                        "TravelResearch failed: " + e.getMessage() + " (using fallback research)",
                        research);
            }

            String experience;
            ExperienceSections sections;
            emit(listener, "TravelExperience:brief", EXPERIENCE_URL, "discovering", "Fetching agent card from " + EXPERIENCE_URL, "");
            try {
                var experienceAgent = AgenticServices
                        .a2aBuilder(EXPERIENCE_URL, TravelExperience.class)
                        .inputKeys("research")
                        .outputKey("experience")
                        .build();
                emit(listener, "TravelExperience:brief", EXPERIENCE_URL, "running", "Creating experience brief...", "");
                String compactResearch = compactResearchForExperience(research);
                experience = experienceAgent.planExperience(compactResearch);
                if (experience == null || experience.isBlank()) {
                    experience = buildFallbackExperience(compactResearch);
                }
                sections = parseExperienceSections(experience);
                emit(listener, "TravelExperience:brief", EXPERIENCE_URL, sections.brief().isBlank() ? "needs_review" : "done",
                        sections.brief().isBlank() ? "Brief section missing" : sections.brief(),
                        sections.brief());
                emit(listener, "TravelExperience:events", EXPERIENCE_URL, sections.events().isBlank() ? "needs_review" : "done",
                        sections.events().isBlank() ? "Events section missing" : sections.events(),
                        sections.events());
                emit(listener, "TravelExperience:itinerary", EXPERIENCE_URL, sections.itinerary().isBlank() ? "needs_review" : "done",
                        sections.itinerary().isBlank() ? "Itinerary section missing" : sections.itinerary(),
                        sections.itinerary());
            } catch (Exception e) {
                experience = buildFallbackExperience(research);
                sections = parseExperienceSections(experience);
                emit(listener, "TravelExperience:brief", EXPERIENCE_URL, "needs_review",
                        "TravelExperience failed: " + e.getMessage() + " (using fallback brief)", sections.brief());
                emit(listener, "TravelExperience:events", EXPERIENCE_URL, "needs_review",
                        "TravelExperience failed before events (using fallback events)", sections.events());
                emit(listener, "TravelExperience:itinerary", EXPERIENCE_URL, "needs_review",
                        "TravelExperience failed before itinerary (using fallback itinerary)", sections.itinerary());
            }

            String guardian;
            emit(listener, "TravelGuardian", GUARDIAN_URL, "discovering", "Fetching agent card from " + GUARDIAN_URL, "");
            try {
                var guardianAgent = AgenticServices
                        .a2aBuilder(GUARDIAN_URL, TravelGuardian.class)
                        .inputKeys("experience")
                        .outputKey("result")
                        .build();
                emit(listener, "TravelGuardian", GUARDIAN_URL, "running", "Validating budget and feasibility...", "");
                guardian = guardianAgent.validatePlan(experience);
                if (guardian == null || guardian.isBlank()) {
                    guardian = buildFallbackGuardian();
                }
                emit(listener, "TravelGuardian", GUARDIAN_URL, "done", guardian, guardian);
            } catch (Exception e) {
                guardian = buildFallbackGuardian();
                emit(listener, "TravelGuardian", GUARDIAN_URL, "needs_review",
                        "TravelGuardian failed: " + e.getMessage() + " (using fallback guardian)",
                        guardian);
            }

            return new TravelPlanResult(userRequest, research, sections.brief(), sections.events(), sections.itinerary(), guardian);
        }

        private void emit(StepListener listener, String agent, String endpoint, String status, String message, String response) throws IOException {
            if (listener != null) {
                listener.onStep(new StepEvent(agent, endpoint, status, message, response));
            }
        }

        private ExperienceSections parseExperienceSections(String fullText) {
            Map<String, String> sections = new HashMap<>();
            String current = null;
            StringBuilder buffer = new StringBuilder();
            for (String line : fullText.split("\n")) {
                String normalized = line.trim();
                if (normalized.equals("[BRIEF]") || normalized.equals("[EVENTS]") || normalized.equals("[ITINERARY]")) {
                    if (current != null) {
                        sections.put(current, buffer.toString().trim());
                    }
                    current = normalized;
                    buffer = new StringBuilder();
                } else {
                    if (buffer.length() > 0) {
                        buffer.append('\n');
                    }
                    buffer.append(line);
                }
            }
            if (current != null) {
                sections.put(current, buffer.toString().trim());
            }
            String brief = sections.getOrDefault("[BRIEF]", "");
            String events = sections.getOrDefault("[EVENTS]", "");
            String itinerary = sections.getOrDefault("[ITINERARY]", "");
            return new ExperienceSections(brief, events, itinerary);
        }

        private String compactResearchForExperience(String research) {
            String text = research == null ? "" : research.trim();
            if (text.length() <= 2500) {
                return text;
            }
            String requirements = extractSection(text, "Requirements:", "Flights:");
            String flights = extractSection(text, "Flights:", "Hotels:");
            String hotels = extractSection(text, "Hotels:", null);
            return """
                    Requirements:
                    %s

                    Flights (compact):
                    %s

                    Hotels (compact):
                    %s
                    """.formatted(clip(requirements, 800), clip(flights, 900), clip(hotels, 700));
        }

        private String extractSection(String text, String startMarker, String endMarker) {
            int start = text.indexOf(startMarker);
            if (start < 0) {
                return "";
            }
            start += startMarker.length();
            int end = endMarker == null ? text.length() : text.indexOf(endMarker, start);
            if (end < 0) {
                end = text.length();
            }
            return text.substring(start, end).trim();
        }

        private String clip(String value, int max) {
            if (value == null) {
                return "";
            }
            if (value.length() <= max) {
                return value;
            }
            return value.substring(0, max) + "\n...[truncated for A2A payload]";
        }

        private String buildFallbackExperience(String compactResearch) {
            String destination = "your destination";
            for (String line : compactResearch.split("\n")) {
                String normalized = line.trim();
                if (normalized.toLowerCase().startsWith("- destination:")) {
                    destination = normalized.substring(normalized.indexOf(':') + 1).trim();
                    break;
                }
            }
            return """
                    [BRIEF]
                    Stay around central, transit-connected neighborhoods in %s to minimize travel time between conference and evening activities.
                    Focus on walkability, safe late-evening return routes, and clustered venues.

                    [EVENTS]
                    1) Food event: choose a curated food hall or chef tasting menu near the conference district.
                    2) Live music: reserve one evening at a jazz/live venue within 20–30 min transit.
                    3) Cinema: pick one late screening in a major city-center cinema to keep logistics simple.

                    [ITINERARY]
                    Day 1: arrival + hotel check-in + short local dinner.
                    Day 2: conference blocks + food event in evening.
                    Day 3: conference blocks + live music evening.
                    Day 4: morning wrap-up + cinema or free block + departure prep.
                    """.formatted(destination);
        }

        private String buildFallbackGuardian() {
            return """
                    NEEDS REVIEW
                    Guardian response was empty. Keep current plan but manually verify final costs before booking.
                    Suggested action: confirm flight + hotel totals and cap optional evening activities if budget exceeds target.
                    """;
        }

        private String buildFallbackResearch(String userRequest) {
            String destination = "New York";
            String lower = userRequest == null ? "" : userRequest.toLowerCase();
            if (lower.contains("london")) destination = "London";
            if (lower.contains("paris")) destination = "Paris";
            if (lower.contains("berlin")) destination = "Berlin";
            if (lower.contains("tokyo")) destination = "Tokyo";
            return """
                    Requirements:
                    - Destination: %s
                    - Budget: use requested budget
                    - Trip Length: use requested number of days
                    - Month: use requested month
                    - Special Preferences: food event, live music, cinema when requested

                    Flights:
                    Fallback set due model timeout. Use 3 options from Amsterdam with one direct preferred route.

                    Hotels:
                    Fallback set due model timeout. Use 3 city-center options with clear EUR nightly prices.
                    """.formatted(destination);
        }
    }

    interface StepListener {
        void onStep(StepEvent event) throws IOException;
    }

    static class StepEvent {
        final String agent;
        final String endpoint;
        final String status;
        final String message;
        final String response;

        StepEvent(String agent, String endpoint, String status, String message, String response) {
            this.agent = agent;
            this.endpoint = endpoint;
            this.status = status;
            this.message = message;
            this.response = response;
        }

        String toJson() {
            return "{"
                    + "\"agent\":\"" + escapeJson(agent) + "\","
                    + "\"endpoint\":\"" + escapeJson(endpoint) + "\","
                    + "\"status\":\"" + escapeJson(status) + "\","
                    + "\"message\":\"" + escapeJson(message) + "\","
                    + "\"response\":\"" + escapeJson(response) + "\""
                    + "}";
        }
    }

    static class TravelPlanResult {
        final String request;
        final String research;
        final String experienceBrief;
        final String experienceEvents;
        final String experienceItinerary;
        final String guardian;

        TravelPlanResult(String request, String research, String experienceBrief, String experienceEvents, String experienceItinerary, String guardian) {
            this.request = request;
            this.research = research;
            this.experienceBrief = experienceBrief;
            this.experienceEvents = experienceEvents;
            this.experienceItinerary = experienceItinerary;
            this.guardian = guardian;
        }

        String toJson() {
            return "{"
                    + "\"request\":\"" + escapeJson(request) + "\","
                    + "\"research\":\"" + escapeJson(research) + "\","
                    + "\"experienceBrief\":\"" + escapeJson(experienceBrief) + "\","
                    + "\"experienceEvents\":\"" + escapeJson(experienceEvents) + "\","
                    + "\"experienceItinerary\":\"" + escapeJson(experienceItinerary) + "\","
                    + "\"guardian\":\"" + escapeJson(guardian) + "\""
                    + "}";
        }
    }

    record ExperienceSections(String brief, String events, String itinerary) {}

    interface TravelResearch {
        @Agent
        String researchTrip(@V("request") String request);
    }

    interface TravelExperience {
        @Agent
        String planExperience(@V("research") String research);
    }

    interface TravelGuardian {
        @Agent
        String validatePlan(@V("experience") String experience);
    }

    private static void writeSse(OutputStream os, String event, String data) throws IOException {
        String payload = "event: " + event + "\ndata: " + data + "\n\n";
        os.write(payload.getBytes(StandardCharsets.UTF_8));
        os.flush();
    }

    private static void writeSseSafe(OutputStream os, Exception e) {
        try {
            writeSse(os, "agent_error", "{\"message\":\"" + escapeJson(e.getMessage()) + "\"}");
            writeSse(os, "done", "{\"status\":\"error\"}");
        } catch (IOException ignored) {
            // stream already broken
        }
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new LinkedHashMap<>();
        if (query == null || query.isBlank()) {
            return map;
        }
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
        try (InputStream in = TravelOrchestratorApp.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Resource not found: " + path);
            }
            return in.readAllBytes();
        }
    }

    private static String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
