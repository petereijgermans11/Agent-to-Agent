package nl.petereijgermans.warroom.orchestration.stage;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.StepStatus;
import nl.petereijgermans.warroom.domain.TriageResult;
import nl.petereijgermans.warroom.fallback.FallbackResponses;
import nl.petereijgermans.warroom.orchestration.AgentCalls;
import nl.petereijgermans.warroom.orchestration.AgentOutcome;
import nl.petereijgermans.warroom.orchestration.WarRoomTimeline;
import nl.petereijgermans.warroom.orchestration.port.SeniorEngineerPort;
import nl.petereijgermans.warroom.policy.PatternClassifier;

/// Escalates to the Senior Engineer Agent when triage could not classify the pattern.
@ApplicationScoped
public class EscalationStage {

    private static final String AGENT_LABEL = "Senior Engineer Agent";

    private final SeniorEngineerPort seniorEngineer;
    private final PatternClassifier classifier;
    private final FallbackResponses fallbacks;

    public EscalationStage(SeniorEngineerPort seniorEngineer,
                           PatternClassifier classifier,
                           FallbackResponses fallbacks) {
        this.seniorEngineer = seniorEngineer;
        this.classifier = classifier;
        this.fallbacks = fallbacks;
    }

    /// @return the root cause to continue with, and whether escalation was needed
    public Outcome run(String alert, TriageResult triage, WarRoomTimeline timeline) {
        if (!classifier.isUnknownPattern(triage.correlation())) {
            return new Outcome(triage.correlation(), false);
        }

        timeline.step(Actor.TRIAGE_ESCALATE, StepStatus.ESCALATED,
                "Pattern is outside my playbook. Delegating to the Senior Engineer Agent (deep_debug).",
                triage.correlation());
        timeline.discovering(Actor.SENIOR_DEEP_DEBUG);
        timeline.running(Actor.SENIOR_DEEP_DEBUG, "Deep debugging an unknown failure pattern...");

        String findings = "%s%n%s".formatted(triage.analysis(), triage.correlation());
        AgentOutcome outcome = AgentCalls.withFallback(AGENT_LABEL,
                () -> seniorEngineer.deepDebug(alert, findings),
                fallbacks::deepDebug);

        timeline.report(Actor.SENIOR_DEEP_DEBUG, outcome);
        return new Outcome(outcome.output(), true);
    }

    /// Result of the escalation stage.
    public record Outcome(String rootCause, boolean escalated) {
    }
}
