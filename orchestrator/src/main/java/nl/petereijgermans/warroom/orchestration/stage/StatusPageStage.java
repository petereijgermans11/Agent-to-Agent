package nl.petereijgermans.warroom.orchestration.stage;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.fallback.FallbackResponses;
import nl.petereijgermans.warroom.orchestration.AgentCalls;
import nl.petereijgermans.warroom.orchestration.AgentOutcome;
import nl.petereijgermans.warroom.orchestration.WarRoomTimeline;
import nl.petereijgermans.warroom.orchestration.port.CommunicationPort;

/// Publishes the customer-facing status page update once the war room has decided.
@ApplicationScoped
public class StatusPageStage {

    private final CommunicationPort communication;
    private final FallbackResponses fallbacks;

    public StatusPageStage(CommunicationPort communication, FallbackResponses fallbacks) {
        this.communication = communication;
        this.fallbacks = fallbacks;
    }

    public String run(String rootCause, Decision decision, WarRoomTimeline timeline) {
        timeline.running(Actor.COMMS_STATUS_PAGE, "Publishing the customer-facing status page update...");

        AgentOutcome outcome = AgentCalls.withFallback("Comms Agent",
                () -> communication.statusPage(rootCause, decision),
                () -> fallbacks.statusPage(decision));

        timeline.report(Actor.COMMS_STATUS_PAGE, outcome);
        return outcome.output();
    }
}
