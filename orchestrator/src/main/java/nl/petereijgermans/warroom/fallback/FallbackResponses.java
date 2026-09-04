package nl.petereijgermans.warroom.fallback;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Locale;
import nl.petereijgermans.warroom.domain.Decision;

/// Deterministic answers used whenever a remote agent is unreachable, times out or
/// replies with nothing.
///
/// They keep the demo narrative intact while the UI clearly marks the step as
/// `needs_review`.
@ApplicationScoped
public class FallbackResponses {

    public String triageAnalysis(String alert) {
        return """
                - Affected service: checkout-api (from alert payload)
                - Metric moved: error rate up sharply, p99 latency up sharply
                - Key log line: connection is not available, request timed out
                - Blast radius: order write path for checkout traffic
                - First suspicion: saturated resource on the database access path
                Raw alert kept for the report:
                %s
                """.formatted(alert == null ? "" : alert.strip());
    }

    public String triageCorrelation(String alert) {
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

    public String deepDebug() {
        return """
                MECHANISM: Concurrent retries amplify load on an already saturated resource, creating a retry storm.
                WHY TRIAGE MISSED IT: the symptom looks like a plain timeout, so the playbook pattern match failed.
                ROOT CAUSE: Retry amplification turns a small latency regression into a full outage.
                CONFIDENCE: medium
                PATTERN: retry-storm
                REPRODUCTION HINT: replay peak traffic with client retries enabled and watch in-flight request count.
                """;
    }

    public String remediationOptions() {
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

    public String commsPushBack() {
        return """
                Rolling back removes a feature customers already saw announced today.
                Support will get a second wave of tickets about the missing feature.
                A short extra outage is easier to explain than a silent feature removal.
                COMMS POSITION: HOTFIX
                """;
    }

    public String fixRebuttal() {
        return """
                Every extra minute of outage blocks the full order path, not just one feature.
                Rollback is reversible and we can re-ship the feature within the hour.
                I hold my position on the fastest recovery.
                FIX POSITION: ROLLBACK
                """;
    }

    public String statusPage(Decision decision) {
        return """
                TITLE: Degraded checkout availability
                STATUS: identified
                IMPACT: some customers could not complete an order during the incident window
                ACTION: the team applied %s to restore the order path
                NEXT UPDATE: in 15 minutes
                """.formatted(decision.choice().name().toLowerCase(Locale.ROOT));
    }
}
