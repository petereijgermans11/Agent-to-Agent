package nl.petereijgermans.warroom.orchestration.stage;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.TriageResult;
import nl.petereijgermans.warroom.fallback.FallbackResponses;
import nl.petereijgermans.warroom.orchestration.AgentCalls;
import nl.petereijgermans.warroom.orchestration.AgentOutcome;
import nl.petereijgermans.warroom.orchestration.WarRoomTimeline;
import nl.petereijgermans.warroom.orchestration.port.TriagePort;
import nl.petereijgermans.warroom.text.MarkerText;

/// First stage: let the Triage Agent read the alert and correlate it into a root cause.
@ApplicationScoped
public class TriageStage {

    private static final String AGENT_LABEL = "Triage Agent";

    private final TriagePort triage;
    private final FallbackResponses fallbacks;

    public TriageStage(TriagePort triage, FallbackResponses fallbacks) {
        this.triage = triage;
        this.fallbacks = fallbacks;
    }

    public TriageResult run(String alert, WarRoomTimeline timeline) {
        timeline.discovering(Actor.TRIAGE_ANALYZE);
        timeline.running(Actor.TRIAGE_ANALYZE, "Reading logs and metrics for the failing service...");

        AgentOutcome outcome = AgentCalls.withFallback(AGENT_LABEL,
                () -> triage.triage(alert),
                () -> triageDocument(alert));

        TriageResult result = parse(outcome.output(), alert);
        timeline.report(Actor.TRIAGE_ANALYZE,
                outcome.degraded()
                        ? AgentOutcome.degraded(result.analysis(), outcome.note())
                        : AgentOutcome.answered(result.analysis()));
        timeline.done(Actor.TRIAGE_CORRELATE, result.correlation());
        return result;
    }

    private TriageResult parse(String document, String alert) {
        String analysis = MarkerText.section(document, IncidentMarkers.ANALYSIS, IncidentMarkers.CORRELATION);
        String correlation = MarkerText.section(document, IncidentMarkers.CORRELATION, null);
        return new TriageResult(
                analysis.isBlank() ? document.strip() : analysis,
                correlation.isBlank() ? fallbacks.triageCorrelation(alert) : correlation);
    }

    private String triageDocument(String alert) {
        return "%s%n%s%n%n%s%n%s".formatted(
                IncidentMarkers.ANALYSIS, fallbacks.triageAnalysis(alert),
                IncidentMarkers.CORRELATION, fallbacks.triageCorrelation(alert));
    }
}
