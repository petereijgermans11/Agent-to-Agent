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
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

public class IncidentWarRoomApp {

    private static final Logger LOGGER = Logger.getLogger(IncidentWarRoomApp.class.getName());
    private static final int PORT = 8090;

    private static final String TRIAGE_URL = "http://localhost:8082";
    private static final String FIX_URL = "http://localhost:8083";
    private static final String COMMS_URL = "http://localhost:8084";
    private static final String SENIOR_URL = "http://localhost:8085";
    private static final String WAR_ROOM_URL = "http://localhost:8090";

    private static final String DEFAULT_ALERT = """
            SEV2 alert fired at 03:14 UTC.
            service: checkout-api
            error_rate: 0.2% -> 46% within 90 seconds
            p99_latency: 180ms -> 9400ms
            recent log lines:
              WARN  HikariPool-1 - Connection is not available, request timed out after 30000ms
              ERROR checkout-api - could not obtain connection for order write
            last deploy: 11 minutes ago (release 2026.9.4)
            """;

    private static final String STATUS_DISCOVERING = "discovering";
    private static final String STATUS_RUNNING = "running";
    private static final String STATUS_DONE = "done";
    private static final String STATUS_ESCALATED = "escalated";
    private static final String STATUS_AGREED = "agreed";
    private static final String STATUS_NEEDS_REVIEW = "needs_review";

    private static final String AGENT_MONITORING = "Monitoring";
    private static final String AGENT_TRIAGE_LOGS = "Triage:analyze_logs";
    private static final String AGENT_TRIAGE_CORRELATE = "Triage:correlate";
    private static final String AGENT_TRIAGE_ESCALATE = "Triage:escalate";
    private static final String AGENT_SENIOR = "Senior:deep_debug";
    private static final String AGENT_FIX_PROPOSE = "Fix:propose";
    private static final String AGENT_NEGOTIATION_COMMS = "Negotiation:comms";
    private static final String AGENT_NEGOTIATION_FIX = "Negotiation:fix";
    private static final String AGENT_NEGOTIATION_AGREED = "Negotiation:agreed";
    private static final String AGENT_COMMS_STATUS = "Comms:statuspage";
    private static final String AGENT_RESOLVED = "Resolved";

    private static final String FETCHING_AGENT_CARD_PREFIX = "Fetching agent card from ";
    private static final String DONE_OK = "{\"status\":\"ok\"}";
    private static final String DONE_ERROR = "{\"status\":\"error\"}";

    private static final String INPUT_KEY_ALERT = "alert";
    private static final String INPUT_KEY_ROOT_CAUSE = "rootCause";
    private static final String INPUT_KEY_OPTIONS = "options";
    private static final String OUTPUT_KEY_RESULT = "result";

    private static final String MARKER_ANALYSIS = "[ANALYSIS]";
    private static final String MARKER_CORRELATION = "[CORRELATION]";
    private static final String MARKER_TRIAGE_FINDINGS = "[TRIAGE_FINDINGS]";
    private static final String MARKER_COMMS_PUSHBACK = "[COMMS_PUSHBACK]";
    private static final String MARKER_STATUS_PAGE = "[STATUS_PAGE]";
    private static final String MARKER_DECISION = "[DECISION]";
    private static final String MARKER_ROLLBACK = "[ROLLBACK]";
    private static final String MARKER_HOTFIX = "[HOTFIX]";

    private static final String DECISION_ROLLBACK = "ROLLBACK";
    private static final String DECISION_HOTFIX = "HOTFIX";

    private static final String FRONTEND_INDEX_PATH = "/index.html";
    private static final int A2A_CALL_TIMEOUT_SECONDS = 45;
    private static final int ROLLBACK_DOWNTIME_THRESHOLD_MINUTES = 5;

    public static void main(String[] args) throws IOException {
        if (args.length > 0) {
            LOGGER.fine(() -> "Ignoring command line arguments: " + args.length);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", new FrontendHandler());
        server.createContext("/api/incident/stream", new StreamHandler());
        server.start();
        LOGGER.info(() -> "Incident War Room running on http://localhost:" + PORT);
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
            try (InputStream in = IncidentWarRoomApp.class.getResourceAsStream(path)) {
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
            String alert = params.getOrDefault("alert", DEFAULT_ALERT);

            OutputStream os = exchange.getResponseBody();
            try {
                WarRoomEngine engine = new WarRoomEngine();
                IncidentReport report = engine.run(alert, evt -> writeSse(os, EVENT_STEP, evt.toJson()));
                writeSse(os, EVENT_FINAL, report.toJson());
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

    static class WarRoomEngine {

        IncidentReport run(String alert, StepListener listener) throws IOException {
            long startedAt = System.currentTimeMillis();

            emitAlert(alert, listener);

            TriageResult triage = runTriage(alert, listener);
            String rootCause = triage.correlation();
            boolean escalated = false;

            if (isUnknownPattern(rootCause)) {
                escalated = true;
                rootCause = runSeniorEscalation(alert, triage, listener);
            }

            String options = runFixProposal(rootCause, listener);
            Decision decision = runNegotiation(options, listener);
            String statusPage = runStatusPage(rootCause, decision, listener);

            long elapsedSeconds = (System.currentTimeMillis() - startedAt) / 1000;
            String actionLog = buildActionLog(triage, escalated, decision, elapsedSeconds);

            emit(listener, AGENT_RESOLVED, WAR_ROOM_URL, STATUS_DONE,
                    "Incident closed after " + elapsedSeconds + "s. Decision: " + decision.choice() + ".",
                    actionLog);

            return new IncidentReport(alert, triage.analysis(), rootCause, escalated,
                    options, decision.choice(), decision.reason(), statusPage, actionLog);
        }

        private void emitAlert(String alert, StepListener listener) throws IOException {
            emit(listener, AGENT_MONITORING, WAR_ROOM_URL, STATUS_RUNNING,
                    "Anomaly detected. Opening A2A incident task and paging the Triage Agent.", alert);
        }

        private TriageResult runTriage(String alert, StepListener listener) throws IOException {
            emit(listener, AGENT_TRIAGE_LOGS, TRIAGE_URL, STATUS_DISCOVERING,
                    FETCHING_AGENT_CARD_PREFIX + TRIAGE_URL, "");
            try {
                var triageAgent = AgenticServices
                        .a2aBuilder(TRIAGE_URL, Triage.class)
                        .inputKeys(INPUT_KEY_ALERT)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                emit(listener, AGENT_TRIAGE_LOGS, TRIAGE_URL, STATUS_RUNNING,
                        "Reading logs and metrics for the failing service...", "");

                String raw = callWithTimeout(() -> triageAgent.triageIncident(alert), AGENT_TRIAGE_LOGS);
                if (raw == null || raw.isBlank()) {
                    return emitTriageFallback(alert, listener,
                            "Triage returned empty output. Applied deterministic triage fallback.");
                }

                String analysis = extractSection(raw, MARKER_ANALYSIS, MARKER_CORRELATION);
                String correlation = extractSection(raw, MARKER_CORRELATION, null);
                if (analysis.isBlank()) {
                    analysis = raw.trim();
                }
                if (correlation.isBlank()) {
                    correlation = buildFallbackCorrelation(alert);
                }

                emit(listener, AGENT_TRIAGE_LOGS, TRIAGE_URL, STATUS_DONE, analysis, analysis);
                emit(listener, AGENT_TRIAGE_CORRELATE, TRIAGE_URL, STATUS_DONE, correlation, correlation);
                return new TriageResult(analysis, correlation);
            } catch (RuntimeException e) {
                return emitTriageFallback(alert, listener,
                        "Triage failed: " + e.getMessage() + " (applied deterministic triage fallback)");
            }
        }

        private TriageResult emitTriageFallback(String alert, StepListener listener, String reason) throws IOException {
            String analysis = buildFallbackAnalysis(alert);
            String correlation = buildFallbackCorrelation(alert);
            emit(listener, AGENT_TRIAGE_LOGS, TRIAGE_URL, STATUS_NEEDS_REVIEW, reason, analysis);
            emit(listener, AGENT_TRIAGE_CORRELATE, TRIAGE_URL, STATUS_DONE, correlation, correlation);
            return new TriageResult(analysis, correlation);
        }

        private String runSeniorEscalation(String alert, TriageResult triage, StepListener listener) throws IOException {
            emit(listener, AGENT_TRIAGE_ESCALATE, TRIAGE_URL, STATUS_ESCALATED,
                    "Pattern is outside my playbook. Delegating to the Senior Engineer Agent (deep_debug).",
                    triage.correlation());
            emit(listener, AGENT_SENIOR, SENIOR_URL, STATUS_DISCOVERING,
                    FETCHING_AGENT_CARD_PREFIX + SENIOR_URL, "");

            String payload = alert + "\n" + MARKER_TRIAGE_FINDINGS + "\n"
                    + triage.analysis() + "\n" + triage.correlation();
            try {
                var seniorAgent = AgenticServices
                        .a2aBuilder(SENIOR_URL, SeniorEngineer.class)
                        .inputKeys(INPUT_KEY_ALERT)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                emit(listener, AGENT_SENIOR, SENIOR_URL, STATUS_RUNNING,
                        "Deep debugging an unknown failure pattern...", "");

                String deepResult = callWithTimeout(() -> seniorAgent.deepDebug(payload), AGENT_SENIOR);
                if (deepResult == null || deepResult.isBlank()) {
                    deepResult = buildFallbackDeepDebug();
                    emit(listener, AGENT_SENIOR, SENIOR_URL, STATUS_NEEDS_REVIEW,
                            "Senior Engineer returned empty output. Applied deterministic deep-debug fallback.",
                            deepResult);
                    return deepResult;
                }
                emit(listener, AGENT_SENIOR, SENIOR_URL, STATUS_DONE, deepResult, deepResult);
                return deepResult;
            } catch (RuntimeException e) {
                String fallback = buildFallbackDeepDebug();
                emit(listener, AGENT_SENIOR, SENIOR_URL, STATUS_NEEDS_REVIEW,
                        "Senior Engineer failed: " + e.getMessage() + " (applied deep-debug fallback)", fallback);
                return fallback;
            }
        }

        private String runFixProposal(String rootCause, StepListener listener) throws IOException {
            emit(listener, AGENT_FIX_PROPOSE, FIX_URL, STATUS_DISCOVERING,
                    FETCHING_AGENT_CARD_PREFIX + FIX_URL, "");
            try {
                var fixAgent = AgenticServices
                        .a2aBuilder(FIX_URL, Fix.class)
                        .inputKeys(INPUT_KEY_ROOT_CAUSE)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                emit(listener, AGENT_FIX_PROPOSE, FIX_URL, STATUS_RUNNING,
                        "Weighing rollback against hotfix...", "");

                String options = callWithTimeout(() -> fixAgent.proposeRemediation(rootCause), AGENT_FIX_PROPOSE);
                if (options == null || options.isBlank()) {
                    options = buildFallbackOptions();
                    emit(listener, AGENT_FIX_PROPOSE, FIX_URL, STATUS_NEEDS_REVIEW,
                            "Fix Agent returned empty output. Applied deterministic remediation options.", options);
                    return options;
                }
                emit(listener, AGENT_FIX_PROPOSE, FIX_URL, STATUS_DONE, options, options);
                return options;
            } catch (RuntimeException e) {
                String fallback = buildFallbackOptions();
                emit(listener, AGENT_FIX_PROPOSE, FIX_URL, STATUS_NEEDS_REVIEW,
                        "Fix Agent failed: " + e.getMessage() + " (applied remediation fallback)", fallback);
                return fallback;
            }
        }

        private Decision runNegotiation(String options, StepListener listener) throws IOException {
            String commsArgument = runCommsPushBack(options, listener);
            String fixReply = runFixRebuttal(options, commsArgument, listener);

            Decision decision = decide(options, commsArgument, fixReply);
            emit(listener, AGENT_NEGOTIATION_AGREED, WAR_ROOM_URL, STATUS_AGREED,
                    "War room decision: " + decision.choice() + ". " + decision.reason(),
                    decision.choice() + "\n" + decision.reason());
            return decision;
        }

        private String runCommsPushBack(String options, StepListener listener) throws IOException {
            emit(listener, AGENT_NEGOTIATION_COMMS, COMMS_URL, STATUS_RUNNING,
                    "Comms Agent challenges the remediation on customer impact.", "");
            try {
                var commsAgent = AgenticServices
                        .a2aBuilder(COMMS_URL, Comms.class)
                        .inputKeys(INPUT_KEY_OPTIONS)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                String pushBack = callWithTimeout(() -> commsAgent.notifyStakeholders(options), AGENT_NEGOTIATION_COMMS);
                if (pushBack == null || pushBack.isBlank()) {
                    pushBack = buildFallbackCommsPushBack();
                    emit(listener, AGENT_NEGOTIATION_COMMS, COMMS_URL, STATUS_DONE,
                            pushBack, "Comms fallback argument applied.");
                    return pushBack;
                }
                emit(listener, AGENT_NEGOTIATION_COMMS, COMMS_URL, STATUS_DONE, pushBack, pushBack);
                return pushBack;
            } catch (RuntimeException e) {
                String fallback = buildFallbackCommsPushBack();
                emit(listener, AGENT_NEGOTIATION_COMMS, COMMS_URL, STATUS_DONE,
                        "Comms Agent failed: " + e.getMessage() + " (applied fallback argument)", fallback);
                return fallback;
            }
        }

        private String runFixRebuttal(String options, String commsArgument, StepListener listener) throws IOException {
            emit(listener, AGENT_NEGOTIATION_FIX, FIX_URL, STATUS_RUNNING,
                    "Fix Agent answers the customer-impact objection.", "");
            String payload = options + "\n" + MARKER_COMMS_PUSHBACK + "\n" + commsArgument;
            try {
                var fixAgent = AgenticServices
                        .a2aBuilder(FIX_URL, Fix.class)
                        .inputKeys(INPUT_KEY_ROOT_CAUSE)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                String reply = callWithTimeout(() -> fixAgent.proposeRemediation(payload), AGENT_NEGOTIATION_FIX);
                if (reply == null || reply.isBlank()) {
                    reply = buildFallbackFixRebuttal();
                    emit(listener, AGENT_NEGOTIATION_FIX, FIX_URL, STATUS_DONE,
                            reply, "Fix fallback rebuttal applied.");
                    return reply;
                }
                emit(listener, AGENT_NEGOTIATION_FIX, FIX_URL, STATUS_DONE, reply, reply);
                return reply;
            } catch (RuntimeException e) {
                String fallback = buildFallbackFixRebuttal();
                emit(listener, AGENT_NEGOTIATION_FIX, FIX_URL, STATUS_DONE,
                        "Fix Agent failed: " + e.getMessage() + " (applied fallback rebuttal)", fallback);
                return fallback;
            }
        }

        private String runStatusPage(String rootCause, Decision decision, StepListener listener) throws IOException {
            emit(listener, AGENT_COMMS_STATUS, COMMS_URL, STATUS_RUNNING,
                    "Publishing the customer-facing status page update...", "");
            String payload = MARKER_STATUS_PAGE + "\n" + rootCause + "\n"
                    + MARKER_DECISION + "\n" + decision.choice() + " - " + decision.reason();
            try {
                var commsAgent = AgenticServices
                        .a2aBuilder(COMMS_URL, Comms.class)
                        .inputKeys(INPUT_KEY_OPTIONS)
                        .outputKey(OUTPUT_KEY_RESULT)
                        .build();
                String statusPage = callWithTimeout(() -> commsAgent.notifyStakeholders(payload), AGENT_COMMS_STATUS);
                if (statusPage == null || statusPage.isBlank()) {
                    statusPage = buildFallbackStatusPage(decision);
                    emit(listener, AGENT_COMMS_STATUS, COMMS_URL, STATUS_DONE,
                            statusPage, "Status page fallback applied.");
                    return statusPage;
                }
                emit(listener, AGENT_COMMS_STATUS, COMMS_URL, STATUS_DONE, statusPage, statusPage);
                return statusPage;
            } catch (RuntimeException e) {
                String fallback = buildFallbackStatusPage(decision);
                emit(listener, AGENT_COMMS_STATUS, COMMS_URL, STATUS_DONE,
                        "Comms Agent failed: " + e.getMessage() + " (applied status page fallback)", fallback);
                return fallback;
            }
        }

        private Decision decide(String options, String commsArgument, String fixReply) {
            String fixPosition = extractPosition(fixReply, "FIX POSITION:");
            String commsPosition = extractPosition(commsArgument, "COMMS POSITION:");

            if (fixPosition.equals(commsPosition) && !fixPosition.isBlank()) {
                return new Decision(fixPosition,
                        "Both agents converged on the same option, so no tie-break rule was needed.");
            }

            int hotfixEta = extractEtaMinutes(options, MARKER_HOTFIX);
            if (hotfixEta > ROLLBACK_DOWNTIME_THRESHOLD_MINUTES) {
                return new Decision(DECISION_ROLLBACK,
                        "Agents disagreed. Hotfix ETA of " + hotfixEta + " min exceeds the "
                                + ROLLBACK_DOWNTIME_THRESHOLD_MINUTES + " min downtime budget, so the war room rule picks rollback.");
            }
            return new Decision(DECISION_HOTFIX,
                    "Agents disagreed. Hotfix fits inside the " + ROLLBACK_DOWNTIME_THRESHOLD_MINUTES
                            + " min downtime budget, so the customer-facing feature is preserved.");
        }

        private String extractPosition(String text, String marker) {
            if (text == null) {
                return "";
            }
            int index = text.toUpperCase(Locale.ROOT).indexOf(marker);
            if (index < 0) {
                return "";
            }
            String tail = text.substring(index + marker.length()).toUpperCase(Locale.ROOT);
            if (tail.contains(DECISION_ROLLBACK)) {
                return DECISION_ROLLBACK;
            }
            if (tail.contains(DECISION_HOTFIX)) {
                return DECISION_HOTFIX;
            }
            return "";
        }

        private int extractEtaMinutes(String options, String sectionMarker) {
            if (options == null) {
                return -1;
            }
            int sectionStart = options.indexOf(sectionMarker);
            if (sectionStart < 0) {
                return -1;
            }
            String section = options.substring(sectionStart);
            int etaIndex = section.toUpperCase(Locale.ROOT).indexOf("ETA:");
            if (etaIndex < 0) {
                return -1;
            }
            String tail = section.substring(etaIndex + "ETA:".length());
            StringBuilder digits = new StringBuilder();
            for (int i = 0; i < tail.length(); i++) {
                char ch = tail.charAt(i);
                if (Character.isDigit(ch)) {
                    digits.append(ch);
                } else if (!digits.isEmpty()) {
                    break;
                }
            }
            if (digits.isEmpty()) {
                return -1;
            }
            return Integer.parseInt(digits.toString());
        }

        private boolean isUnknownPattern(String correlation) {
            if (correlation == null || correlation.isBlank()) {
                return true;
            }
            String normalized = correlation.toLowerCase(Locale.ROOT);
            if (normalized.contains("pattern: unknown") || normalized.contains("confidence: low")) {
                return true;
            }
            return !(normalized.contains("pool")
                    || normalized.contains("timeout")
                    || normalized.contains("memory")
                    || normalized.contains("disk")
                    || normalized.contains("deploy"));
        }

        private String buildActionLog(TriageResult triage, boolean escalated, Decision decision, long elapsedSeconds) {
            return """
                    1. Monitoring Agent opened the incident task from the alert payload.
                    2. Triage Agent ran analyze_logs and correlate.
                    3. Escalation to Senior Engineer (deep_debug): %s
                    4. Fix Agent proposed rollback and hotfix options.
                    5. Comms Agent challenged the customer impact.
                    6. War room decision: %s (%s)
                    7. Comms Agent published the status page update.
                    Time to resolution: %ds
                    Triage headline: %s
                    """.formatted(
                    escalated ? "yes" : "no",
                    decision.choice(),
                    decision.reason(),
                    elapsedSeconds,
                    firstLine(triage.correlation()));
        }

        private String firstLine(String text) {
            if (text == null || text.isBlank()) {
                return "not recorded";
            }
            return text.strip().split("\n")[0].strip();
        }

        private String buildFallbackAnalysis(String alert) {
            return """
                    - Affected service: checkout-api (from alert payload)
                    - Metric moved: error rate up sharply, p99 latency up sharply
                    - Key log line: connection is not available, request timed out
                    - Blast radius: order write path for checkout traffic
                    - First suspicion: saturated resource on the database access path
                    Raw alert kept for the report:
                    %s
                    """.formatted(alert.strip());
        }

        private String buildFallbackCorrelation(String alert) {
            String pattern = alert != null && alert.toLowerCase(Locale.ROOT).contains("pool")
                    ? "connection-pool"
                    : "unknown";
            return """
                    ROOT CAUSE: Database connection pool saturation on checkout-api after the latest release.
                    CONFIDENCE: medium
                    PATTERN: %s
                    EVIDENCE: repeated "Connection is not available, request timed out" warnings from HikariPool-1
                    """.formatted(pattern);
        }

        private String buildFallbackDeepDebug() {
            return """
                    MECHANISM: Concurrent retries amplify load on an already saturated resource, creating a retry storm.
                    WHY TRIAGE MISSED IT: the symptom looks like a plain timeout, so the playbook pattern match failed.
                    ROOT CAUSE: Retry amplification turns a small latency regression into a full outage.
                    CONFIDENCE: medium
                    PATTERN: retry-storm
                    REPRODUCTION HINT: replay peak traffic with client retries enabled and watch in-flight request count.
                    """;
        }

        private String buildFallbackOptions() {
            return """
                    [ROLLBACK]
                    Action: revert to the last healthy release and drain the bad instances
                    ETA: 3
                    Risk: low, but the newest shipped feature disappears for customers
                    Cost: visible feature loss until a forward fix lands

                    [HOTFIX]
                    Action: raise the connection pool ceiling and redeploy the affected service
                    ETA: 12
                    Risk: medium, the fix is written under time pressure
                    Cost: longer outage while the build and deploy run
                    """;
        }

        private String buildFallbackCommsPushBack() {
            return """
                    Rolling back removes a feature customers already saw announced today.
                    Support will get a second wave of tickets about the missing feature.
                    A short extra outage is easier to explain than a silent feature removal.
                    COMMS POSITION: HOTFIX
                    """;
        }

        private String buildFallbackFixRebuttal() {
            return """
                    Every extra minute of outage blocks the full order path, not just one feature.
                    Rollback is reversible and we can re-ship the feature within the hour.
                    I hold my position on the fastest recovery.
                    FIX POSITION: ROLLBACK
                    """;
        }

        private String buildFallbackStatusPage(Decision decision) {
            return """
                    TITLE: Degraded checkout availability
                    STATUS: identified
                    IMPACT: some customers could not complete an order during the incident window
                    ACTION: the team applied %s to restore the order path
                    NEXT UPDATE: in 15 minutes
                    """.formatted(decision.choice().toLowerCase(Locale.ROOT));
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

        private void emit(StepListener listener, String agent, String endpoint, String status,
                          String message, String response) throws IOException {
            if (listener != null) {
                listener.onStep(new StepEvent(agent, endpoint, status, message, response));
            }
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

        @FunctionalInterface
        private interface UnsafeSupplier<T> {
            T get();
        }
    }

    interface StepListener {
        void onStep(StepEvent event) throws IOException;
    }

    record TriageResult(String analysis, String correlation) {
    }

    record Decision(String choice, String reason) {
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

    static class IncidentReport {
        final String alert;
        final String triageAnalysis;
        final String rootCause;
        final boolean escalated;
        final String remediationOptions;
        final String decision;
        final String decisionReason;
        final String statusPage;
        final String actionLog;

        IncidentReport(String alert, String triageAnalysis, String rootCause, boolean escalated,
                       String remediationOptions, String decision, String decisionReason,
                       String statusPage, String actionLog) {
            this.alert = alert;
            this.triageAnalysis = triageAnalysis;
            this.rootCause = rootCause;
            this.escalated = escalated;
            this.remediationOptions = remediationOptions;
            this.decision = decision;
            this.decisionReason = decisionReason;
            this.statusPage = statusPage;
            this.actionLog = actionLog;
        }

        String toJson() {
            return "{"
                    + "\"alert\":\"" + escapeJson(alert) + "\","
                    + "\"triageAnalysis\":\"" + escapeJson(triageAnalysis) + "\","
                    + "\"rootCause\":\"" + escapeJson(rootCause) + "\","
                    + "\"escalated\":" + escalated + ","
                    + "\"remediationOptions\":\"" + escapeJson(remediationOptions) + "\","
                    + "\"decision\":\"" + escapeJson(decision) + "\","
                    + "\"decisionReason\":\"" + escapeJson(decisionReason) + "\","
                    + "\"statusPage\":\"" + escapeJson(statusPage) + "\","
                    + "\"actionLog\":\"" + escapeJson(actionLog) + "\""
                    + "}";
        }
    }

    interface Triage {
        @Agent
        String triageIncident(@V("alert") String alert);
    }

    interface SeniorEngineer {
        @Agent
        String deepDebug(@V("alert") String alert);
    }

    interface Fix {
        @Agent
        String proposeRemediation(@V("rootCause") String rootCause);
    }

    interface Comms {
        @Agent
        String notifyStakeholders(@V("options") String options);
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
