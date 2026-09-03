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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

public class TravelOrchestratorApp {

    private static final Logger LOGGER = Logger.getLogger(TravelOrchestratorApp.class.getName());
    private static final int PORT = 8090;
    private static final String RESEARCH_URL = "http://localhost:8082";
    private static final String EXPERIENCE_URL = "http://localhost:8083";
    private static final String GUARDIAN_URL = "http://localhost:8084";
    private static final String DEFAULT_REQUEST = "Plan a 4-day trip to Lisbon";
    private static final String STATUS_DISCOVERING = "discovering";
    private static final String STATUS_RUNNING = "running";
    private static final String STATUS_DONE = "done";
    private static final String STATUS_APPROVED = "approved";
    private static final String STATUS_NEEDS_REVIEW = "needs_review";
    private static final String AGENT_TRAVEL_RESEARCH = "TravelResearch";
    private static final String AGENT_TRAVEL_EXPERIENCE_BRIEF = "TravelExperience:brief";
    private static final String AGENT_TRAVEL_EXPERIENCE_EVENTS = "TravelExperience:events";
    private static final String AGENT_TRAVEL_EXPERIENCE_ITINERARY = "TravelExperience:itinerary";
    private static final String AGENT_TRAVEL_GUARDIAN = "TravelGuardian";
    private static final String AGENT_TRAVEL_NEGOTIATION = "TravelNegotiation";
    private static final String AGENT_TRAVEL_NEGOTIATION_GUARDIAN = "TravelNegotiation:guardian";
    private static final String AGENT_TRAVEL_NEGOTIATION_CURATOR = "TravelNegotiation:curator";
    private static final String AGENT_TRAVEL_NEGOTIATION_APPROVED = "TravelNegotiation:approved";
    private static final String FETCHING_AGENT_CARD_PREFIX = "Fetching agent card from ";
    private static final String DONE_OK = "{\"status\":\"ok\"}";
    private static final String DONE_ERROR = "{\"status\":\"error\"}";
    private static final int RESEARCH_COMPACT_LIMIT = 2500;
    private static final int A2A_CALL_TIMEOUT_SECONDS = 45;
    private static final String FRONTEND_INDEX_PATH = "/index.html";
    private static final String OUTPUT_KEY_RESEARCH = "research";
    private static final String OUTPUT_KEY_EXPERIENCE = "experience";
    private static final String OUTPUT_KEY_RESULT = "result";
    private static final String INPUT_KEY_RESEARCH = "research";
    private static final String INPUT_KEY_EXPERIENCE = "experience";
    private static final String TRUNCATED_SUFFIX = "\n...[truncated for A2A payload]";
    private static final int CLIP_REQUIREMENTS = 800;
    private static final int CLIP_FLIGHTS = 900;
    private static final int CLIP_HOTELS = 700;

    public static void main(String[] args) throws IOException {
        if (args.length > 0) {
            LOGGER.fine(() -> "Ignoring command line arguments: " + args.length);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", new FrontendHandler());
        server.createContext("/api/travel-plan/stream", new StreamHandler());
        server.start();
        LOGGER.info(() -> "Travel Planner UI running on http://localhost:" + PORT);
    }

    static class FrontendHandler implements HttpHandler {
        private static final String FRONTEND_ROOT = "/frontend/browser";

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String requestPath = exchange.getRequestURI().getPath();
            String resourcePath = toResourcePath(requestPath);
            byte[] content;
            String contentType;
            try {
                content = readResource(resourcePath);
                contentType = contentType(resourcePath);
            } catch (IOException _) {
                content = readResource(FRONTEND_ROOT + FRONTEND_INDEX_PATH);
                contentType = "text/html; charset=utf-8";
            }
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, content.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(content);
            }
        }

        private static String toResourcePath(String requestPath) {
            if (requestPath == null || requestPath.isBlank() || "/".equals(requestPath)) {
                return FRONTEND_ROOT + FRONTEND_INDEX_PATH;
            }
            String path = FRONTEND_ROOT + requestPath;
            if (path.contains("..")) {
                return FRONTEND_ROOT + FRONTEND_INDEX_PATH;
            }
            return path;
        }

        private static String contentType(String path) {
            if (path.endsWith(".js")) {
                return "application/javascript; charset=utf-8";
            }
            if (path.endsWith(".css")) {
                return "text/css; charset=utf-8";
            }
            if (path.endsWith(".json")) {
                return "application/json; charset=utf-8";
            }
            if (path.endsWith(".svg")) {
                return "image/svg+xml";
            }
            if (path.endsWith(".ico")) {
                return "image/x-icon";
            }
            if (path.endsWith(".png")) {
                return "image/png";
            }
            if (path.endsWith(".html")) {
                return "text/html; charset=utf-8";
            }
            return "text/plain; charset=utf-8";
        }

        private static byte[] readResource(String path) throws IOException {
            try (InputStream in = TravelOrchestratorApp.class.getResourceAsStream(path)) {
                if (in == null) {
                    throw new IOException("Resource not found: " + path);
                }
                return in.readAllBytes();
            }
        }
    }

    static class StreamHandler implements HttpHandler {
        private static final String EVENT_STEP = "step";
        private static final String EVENT_FINAL = "final";
        private static final String EVENT_DONE = "done";
        private static final String EVENT_AGENT_ERROR = "agent_error";

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.sendResponseHeaders(200, 0);

            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
            String request = params.getOrDefault("request", DEFAULT_REQUEST);

            OutputStream os = exchange.getResponseBody();
            try {
                PlannerEngine engine = new PlannerEngine();
                TravelPlanResult result = engine.run(request, evt -> writeSse(os, EVENT_STEP, evt.toJson()));
                writeSse(os, EVENT_FINAL, result.toJson());
                writeSse(os, EVENT_DONE, DONE_OK);
            } catch (IOException | RuntimeException e) {
                writeSseSafe(os, e.getMessage());
            } finally {
                os.close();
            }
        }

        private static Map<String, String> parseQuery(String query) {
            Map<String, String> map = new LinkedHashMap<>();
            if (query == null || query.isBlank()) {
                return map;
            }
            for (String pair : query.split("&")) {
                String[] kv = pair.split("=", 2);
                String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
                String value = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
                map.put(key, value);
            }
            return map;
        }

        private static void writeSse(OutputStream os, String event, String data) throws IOException {
            String payload = "event: " + event + "\ndata: " + data + "\n\n";
            os.write(payload.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        private static void writeSseSafe(OutputStream os, String errorMessage) {
            try {
                writeSse(os, EVENT_AGENT_ERROR, "{\"message\":\"" + escapeJson(errorMessage) + "\"}");
                writeSse(os, EVENT_DONE, DONE_ERROR);
            } catch (IOException _) {
                LOGGER.fine("SSE connection already closed while reporting error.");
            }
        }
    }

    static class PlannerEngine {

        TravelPlanResult run(String userRequest, StepListener listener) throws IOException {
            String research = runResearch(userRequest, listener);
            ExperienceSections sections = runExperience(research, listener);
            String guardian = runGuardian(userRequest, toExperiencePayload(sections), listener);
            if (needsNegotiation(guardian)) {
                sections = runNegotiation(research, sections, guardian, listener);
                guardian = runGuardian(userRequest, toExperiencePayload(sections), listener);
            } else {
                emit(listener, AGENT_TRAVEL_NEGOTIATION, EXPERIENCE_URL, STATUS_DONE,
                        "No negotiation needed. Budget Guardian accepted the plan directly.", "No negotiation needed.");
            }
            return new TravelPlanResult(userRequest, research, sections.brief(), sections.events(), sections.itinerary(), guardian);
        }

        private String runResearch(String userRequest, StepListener listener) throws IOException {
            emit(listener, AGENT_TRAVEL_RESEARCH, RESEARCH_URL, STATUS_DISCOVERING, FETCHING_AGENT_CARD_PREFIX + RESEARCH_URL, "");
            try {
                var researchAgent = AgenticServices
                        .a2aBuilder(RESEARCH_URL, TravelResearch.class)
                        .inputKeys("request")
                        .outputKey(OUTPUT_KEY_RESEARCH)
                        .build();
                emit(listener, AGENT_TRAVEL_RESEARCH, RESEARCH_URL, STATUS_RUNNING, "Researching requirements, flights and hotels...", "");
                String research = callWithTimeout(
                        () -> researchAgent.researchTrip(userRequest),
                        AGENT_TRAVEL_RESEARCH
                );
                if (research == null || research.isBlank()) {
                    research = buildFallbackResearch(userRequest);
                    emit(listener, AGENT_TRAVEL_RESEARCH, RESEARCH_URL, STATUS_NEEDS_REVIEW,
                            "TravelResearch returned empty output, using fallback research.", research);
                    return research;
                }
                emit(listener, AGENT_TRAVEL_RESEARCH, RESEARCH_URL, STATUS_DONE, research, research);
                return research;
            } catch (RuntimeException e) {
                String fallback = buildFallbackResearch(userRequest);
                emit(listener, AGENT_TRAVEL_RESEARCH, RESEARCH_URL, STATUS_NEEDS_REVIEW,
                        "TravelResearch failed: " + e.getMessage() + " (using fallback research)", fallback);
                return fallback;
            }
        }

        private ExperienceSections runExperience(String research, StepListener listener) throws IOException {
            emit(listener, AGENT_TRAVEL_EXPERIENCE_BRIEF, EXPERIENCE_URL, STATUS_DISCOVERING, FETCHING_AGENT_CARD_PREFIX + EXPERIENCE_URL, "");
            String compactResearch = compactResearchForExperience(research);
            try {
                var experienceAgent = AgenticServices
                        .a2aBuilder(EXPERIENCE_URL, TravelExperience.class)
                        .inputKeys(INPUT_KEY_RESEARCH)
                        .outputKey(OUTPUT_KEY_EXPERIENCE)
                        .build();
                emit(listener, AGENT_TRAVEL_EXPERIENCE_BRIEF, EXPERIENCE_URL, STATUS_RUNNING, "Creating experience brief...", "");
                String experience = callWithTimeout(
                        () -> experienceAgent.planExperience(compactResearch),
                        "TravelExperience"
                );
                if (experience == null || experience.isBlank()) {
                    experience = buildFallbackExperience(compactResearch);
                }
                return emitExperienceSections(listener, parseExperienceSections(experience));
            } catch (RuntimeException e) {
                ExperienceSections fallbackSections = parseExperienceSections(buildFallbackExperience(compactResearch));
                emit(listener, AGENT_TRAVEL_EXPERIENCE_BRIEF, EXPERIENCE_URL, STATUS_NEEDS_REVIEW,
                        "TravelExperience failed: " + e.getMessage() + " (using fallback brief)", fallbackSections.brief());
                emit(listener, AGENT_TRAVEL_EXPERIENCE_EVENTS, EXPERIENCE_URL, STATUS_NEEDS_REVIEW,
                        "TravelExperience failed before events (using fallback events)", fallbackSections.events());
                emit(listener, AGENT_TRAVEL_EXPERIENCE_ITINERARY, EXPERIENCE_URL, STATUS_NEEDS_REVIEW,
                        "TravelExperience failed before itinerary (using fallback itinerary)", fallbackSections.itinerary());
                return fallbackSections;
            }
        }

        private String runGuardian(String userRequest, String experience, StepListener listener) throws IOException {
            emit(listener, AGENT_TRAVEL_GUARDIAN, GUARDIAN_URL, STATUS_DISCOVERING, FETCHING_AGENT_CARD_PREFIX + GUARDIAN_URL, "");
            try {
                var guardianAgent = AgenticServices
                        .a2aBuilder(GUARDIAN_URL, TravelGuardian.class)
                        .inputKeys(INPUT_KEY_EXPERIENCE)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                emit(listener, AGENT_TRAVEL_GUARDIAN, GUARDIAN_URL, STATUS_RUNNING, "Validating budget and feasibility...", "");
                String guardian = callWithTimeout(
                        () -> guardianAgent.validatePlan(experience),
                        AGENT_TRAVEL_GUARDIAN
                );
                if (guardian == null || guardian.isBlank()) {
                    guardian = buildFallbackGuardian(userRequest, experience);
                }
                emit(listener, AGENT_TRAVEL_GUARDIAN, GUARDIAN_URL, STATUS_DONE, guardian, guardian);
                return guardian;
            } catch (RuntimeException e) {
                String fallback = buildFallbackGuardian(userRequest, experience);
                emit(listener, AGENT_TRAVEL_GUARDIAN, GUARDIAN_URL, STATUS_NEEDS_REVIEW,
                        "TravelGuardian failed: " + e.getMessage() + " (using fallback guardian)", fallback);
                return fallback;
            }
        }

        private ExperienceSections runNegotiation(
                String research,
                ExperienceSections currentSections,
                String guardianFeedback,
                StepListener listener
        ) throws IOException {
            emit(listener, AGENT_TRAVEL_NEGOTIATION, EXPERIENCE_URL, STATUS_RUNNING,
                    "Budget Guardian opens a negotiation with the Experience Curator.", "");
            emit(listener, AGENT_TRAVEL_NEGOTIATION_GUARDIAN, GUARDIAN_URL, STATUS_RUNNING,
                    buildGuardianNegotiationPrompt(guardianFeedback, currentSections), guardianFeedback);
            String negotiationInput = """
                    [RESEARCH]
                    %s

                    [CURRENT_PLAN]
                    %s

                    [GUARDIAN_FEEDBACK]
                    %s

                    Rewrite the plan to reduce total expected cost while preserving:
                    - destination
                    - conference suitability
                    - food event + live music + cinema requirement when requested

                    Return sections exactly as:
                    [BRIEF]
                    ...
                    [EVENTS]
                    ...
                    [ITINERARY]
                    ...
                    """.formatted(
                    compactResearchForExperience(research),
                    toExperiencePayload(currentSections),
                    guardianFeedback
            );
            try {
                var experienceAgent = AgenticServices
                        .a2aBuilder(EXPERIENCE_URL, TravelExperience.class)
                        .inputKeys(INPUT_KEY_RESEARCH)
                        .outputKey(OUTPUT_KEY_EXPERIENCE)
                        .build();
                String negotiatedExperience = callWithTimeout(
                        () -> experienceAgent.planExperience(negotiationInput),
                        AGENT_TRAVEL_NEGOTIATION
                );
                if (negotiatedExperience == null || negotiatedExperience.isBlank()) {
                    ExperienceSections fallback = buildNegotiatedFallback(currentSections);
                    emit(listener, AGENT_TRAVEL_NEGOTIATION_CURATOR, EXPERIENCE_URL, STATUS_DONE,
                            buildCuratorNegotiationReply(fallback), "Negotiation fallback applied.");
                    emit(listener, AGENT_TRAVEL_NEGOTIATION_APPROVED, GUARDIAN_URL, STATUS_APPROVED,
                            "Guardian accepts the cheaper plan and sends it back for a final budget check.",
                            "Approved after fallback.");
                    emit(listener, AGENT_TRAVEL_NEGOTIATION, EXPERIENCE_URL, STATUS_DONE,
                            "Negotiation returned empty output. Applied deterministic budget-optimized alternative.",
                            "Negotiation fallback applied.");
                    return emitExperienceSections(listener, fallback);
                }
                ExperienceSections negotiatedSections = parseExperienceSections(negotiatedExperience);
                emit(listener, AGENT_TRAVEL_NEGOTIATION_CURATOR, EXPERIENCE_URL, STATUS_DONE,
                        buildCuratorNegotiationReply(negotiatedSections), negotiatedExperience);
                emit(listener, AGENT_TRAVEL_NEGOTIATION_APPROVED, GUARDIAN_URL, STATUS_APPROVED,
                        "Guardian smiles: the revised plan trims the evening spend and stays tutorial-friendly.",
                        "Approved after negotiation.");
                emit(listener, AGENT_TRAVEL_NEGOTIATION, EXPERIENCE_URL, STATUS_DONE,
                        "Experience Curator proposed a budget-optimized alternative for Guardian review.",
                        "Negotiation complete.");
                return emitExperienceSections(listener, negotiatedSections);
            } catch (RuntimeException e) {
                ExperienceSections fallback = buildNegotiatedFallback(currentSections);
                emit(listener, AGENT_TRAVEL_NEGOTIATION_CURATOR, EXPERIENCE_URL, STATUS_DONE,
                        buildCuratorNegotiationReply(fallback), "Negotiation fallback applied.");
                emit(listener, AGENT_TRAVEL_NEGOTIATION_APPROVED, GUARDIAN_URL, STATUS_APPROVED,
                        "Guardian accepts the fallback plan and moves to final validation.",
                        "Approved after fallback.");
                emit(listener, AGENT_TRAVEL_NEGOTIATION, EXPERIENCE_URL, STATUS_DONE,
                        "Negotiation failed: " + e.getMessage() + ". Applied deterministic budget-optimized alternative.",
                        "Negotiation fallback applied.");
                return emitExperienceSections(listener, fallback);
            }
        }

        private boolean needsNegotiation(String guardianResponse) {
            if (guardianResponse == null || guardianResponse.isBlank()) {
                return true;
            }
            String normalized = guardianResponse.toLowerCase();
            return normalized.contains("needs review")
                    || normalized.contains("over budget")
                    || normalized.contains("exceeds budget")
                    || normalized.contains("reduce cost")
                    || normalized.contains("too expensive");
        }

        private ExperienceSections emitExperienceSections(StepListener listener, ExperienceSections sections) throws IOException {
            emit(listener, AGENT_TRAVEL_EXPERIENCE_BRIEF, EXPERIENCE_URL,
                    sections.brief().isBlank() ? STATUS_NEEDS_REVIEW : STATUS_DONE,
                    sections.brief().isBlank() ? "Brief section missing" : sections.brief(),
                    sections.brief());
            emit(listener, AGENT_TRAVEL_EXPERIENCE_EVENTS, EXPERIENCE_URL,
                    sections.events().isBlank() ? STATUS_NEEDS_REVIEW : STATUS_DONE,
                    sections.events().isBlank() ? "Events section missing" : sections.events(),
                    sections.events());
            emit(listener, AGENT_TRAVEL_EXPERIENCE_ITINERARY, EXPERIENCE_URL,
                    sections.itinerary().isBlank() ? STATUS_NEEDS_REVIEW : STATUS_DONE,
                    sections.itinerary().isBlank() ? "Itinerary section missing" : sections.itinerary(),
                    sections.itinerary());
            return sections;
        }

        private String toExperiencePayload(ExperienceSections sections) {
            return """
                    [BRIEF]
                    %s

                    [EVENTS]
                    %s

                    [ITINERARY]
                    %s
                    """.formatted(sections.brief(), sections.events(), sections.itinerary());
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
                    if (!buffer.isEmpty()) {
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
            String text;
            if (research == null) {
                text = "";
            } else {
                text = research.trim();
            }
            if (text.length() <= RESEARCH_COMPACT_LIMIT) {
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
                    """.formatted(clip(requirements, CLIP_REQUIREMENTS), clip(flights, CLIP_FLIGHTS), clip(hotels, CLIP_HOTELS));
        }

        private String buildGuardianNegotiationPrompt(String guardianFeedback, ExperienceSections currentSections) {
            return """
                    Guardian note:
                    %s

                    Current plan:
                    %s

                    Ask the curator for a cheaper version that still keeps the tutorial story lively.
                    """.formatted(guardianFeedback, toExperiencePayload(currentSections));
        }

        private String buildCuratorNegotiationReply(ExperienceSections sections) {
            return """
                    Curator reply:
                    - swapped premium choices for lower-cost alternatives
                    - kept one signature evening activity
                    - preserved the destination story and conference flow

                    Revised brief:
                    %s
                    """.formatted(sections.brief());
        }

        private String extractSection(String text, String startMarker, String endMarker) {
            int start = text.indexOf(startMarker);
            if (start < 0) {
                return "";
            }
            start += startMarker.length();
            int end;
            if (endMarker == null) {
                end = text.length();
            } else {
                end = text.indexOf(endMarker, start);
                if (end < 0) {
                    end = text.length();
                }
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
            return value.substring(0, max) + TRUNCATED_SUFFIX;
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

        private String buildFallbackGuardian(String userRequest, String experience) {
            int budget = extractBudgetEur(userRequest);
            int minimumEstimate = estimateMinimumCost();
            String budgetLine = budget > 0 ? budget + " EUR" : "not explicitly provided";
            String verdict = budget > 0 && budget >= minimumEstimate ? "APPROVED WITH CAUTION" : "NEEDS REVIEW";
            String pressure = budget > 0
                    ? (budget >= minimumEstimate ? "within estimated floor, limited margin" : "below estimated floor")
                    : "unknown budget pressure";
            String focus = experience != null && experience.toLowerCase().contains("food")
                    ? "keep one food event, one live music evening and one standard cinema screening"
                    : "prioritize conference blocks and low-cost evening activities";
            return """
                    %s
                    Budget target: %s
                    Heuristic minimum estimate: ~%d EUR (flight + accommodation + local activities)
                    Assessment: %s.
                    Suggested action: %s and confirm final flight/hotel totals before booking.
                    """.formatted(verdict, budgetLine, minimumEstimate, pressure, focus);
        }

        private int estimateMinimumCost() {
            return 1150;
        }

        private int extractBudgetEur(String userRequest) {
            if (userRequest == null) {
                return -1;
            }
            String normalized = userRequest.toLowerCase().replace(",", ".");
            int eurIndex = normalized.indexOf("eur");
            if (eurIndex < 0) {
                return -1;
            }
            String left = normalized.substring(0, eurIndex);
            StringBuilder digits = new StringBuilder();
            for (int i = left.length() - 1; i >= 0; i--) {
                char ch = left.charAt(i);
                if (Character.isDigit(ch)) {
                    digits.append(ch);
                } else if (!digits.isEmpty()) {
                    break;
                }
            }
            if (digits.isEmpty()) {
                return -1;
            }
            return Integer.parseInt(digits.reverse().toString());
        }

        private ExperienceSections buildNegotiatedFallback(ExperienceSections sections) {
            String brief = """
                    %s
                    
                    Budget optimization: prioritize transit-connected 3-star hotel options, flexible flight times,
                    and prebooked bundled tickets for evening activities.
                    """.formatted(sections.brief().isBlank() ? "Keep central, conference-friendly location choices." : sections.brief()).trim();
            String events = """
                    1) Food event: choose fixed-price food hall or lunch tasting instead of premium dinner.
                    2) Live music: pick weekday early-set or local venue with lower cover charge.
                    3) Cinema: choose standard screening (non-premium format) with advance online discount.
                    """;
            String itinerary = """
                    Day 1: arrival + budget dinner near hotel.
                    Day 2: conference + fixed-price food event.
                    Day 3: conference + lower-cost live music early set.
                    Day 4: wrap-up + standard cinema screening + departure prep.
                    """;
            return new ExperienceSections(brief, events, itinerary);
        }

        private String callWithTimeout(UnsafeSupplier<String> call, String agentName) {
            CompletableFuture<String> future = CompletableFuture.supplyAsync(call::get);
            try {
                return future.get(A2A_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                future.cancel(true);
                Thread.currentThread().interrupt();
                throw new IllegalStateException(agentName + " was interrupted: " + e.getMessage(), e);
            } catch (Exception e) {
                future.cancel(true);
                throw new IllegalStateException(agentName + " timed out or failed: " + e.getMessage(), e);
            }
        }

        private String buildFallbackResearch(String userRequest) {
            String destination = "New York";
            String lower = userRequest == null ? "" : userRequest.toLowerCase();
            if (lower.contains("london")) {
                destination = "London";
            }
            if (lower.contains("paris")) {
                destination = "Paris";
            }
            if (lower.contains("berlin")) {
                destination = "Berlin";
            }
            if (lower.contains("tokyo")) {
                destination = "Tokyo";
            }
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

        @FunctionalInterface
        private interface UnsafeSupplier<T> {
            T get();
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

    record ExperienceSections(String brief, String events, String itinerary) {
    }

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
