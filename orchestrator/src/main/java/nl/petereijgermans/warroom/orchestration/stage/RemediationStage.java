package nl.petereijgermans.warroom.orchestration.stage;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.fallback.FallbackResponses;
import nl.petereijgermans.warroom.orchestration.AgentCalls;
import nl.petereijgermans.warroom.orchestration.AgentOutcome;
import nl.petereijgermans.warroom.orchestration.WarRoomTimeline;
import nl.petereijgermans.warroom.orchestration.port.RemediationPort;

/// Asks the Fix Agent for the competing rollback and hotfix options.
@ApplicationScoped
public class RemediationStage {

    private static final String AGENT_LABEL = "Fix Agent";

    private final RemediationPort remediation;
    private final FallbackResponses fallbacks;

    public RemediationStage(RemediationPort remediation, FallbackResponses fallbacks) {
        this.remediation = remediation;
        this.fallbacks = fallbacks;
    }

    public String run(String rootCause, WarRoomTimeline timeline) {
        timeline.discovering(Actor.FIX_PROPOSE);
        timeline.running(Actor.FIX_PROPOSE, "Weighing rollback against hotfix...");

        AgentOutcome outcome = AgentCalls.withFallback(AGENT_LABEL,
                () -> remediation.proposeOptions(rootCause),
                fallbacks::remediationOptions);

        timeline.report(Actor.FIX_PROPOSE, outcome);
        return outcome.output();
    }
}
