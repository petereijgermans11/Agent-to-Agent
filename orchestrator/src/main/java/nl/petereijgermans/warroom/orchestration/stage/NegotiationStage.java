package nl.petereijgermans.warroom.orchestration.stage;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.domain.StepStatus;
import nl.petereijgermans.warroom.fallback.FallbackResponses;
import nl.petereijgermans.warroom.orchestration.AgentCalls;
import nl.petereijgermans.warroom.orchestration.AgentOutcome;
import nl.petereijgermans.warroom.orchestration.WarRoomTimeline;
import nl.petereijgermans.warroom.orchestration.port.CommunicationPort;
import nl.petereijgermans.warroom.orchestration.port.RemediationPort;
import nl.petereijgermans.warroom.policy.DecisionPolicy;

/// Lets the Comms Agent challenge the remediation, lets the Fix Agent answer, and
/// resolves the disagreement through the [DecisionPolicy].
@ApplicationScoped
public class NegotiationStage {

    private final CommunicationPort communication;
    private final RemediationPort remediation;
    private final DecisionPolicy policy;
    private final FallbackResponses fallbacks;

    public NegotiationStage(CommunicationPort communication,
                            RemediationPort remediation,
                            DecisionPolicy policy,
                            FallbackResponses fallbacks) {
        this.communication = communication;
        this.remediation = remediation;
        this.policy = policy;
        this.fallbacks = fallbacks;
    }

    public Decision run(String remediationOptions, WarRoomTimeline timeline) {
        String commsArgument = pushBack(remediationOptions, timeline);
        String fixReply = rebuttal(remediationOptions, commsArgument, timeline);

        Decision decision = policy.decide(remediationOptions, commsArgument, fixReply);
        timeline.step(Actor.NEGOTIATION_AGREED, StepStatus.AGREED,
                "War room decision: %s. %s".formatted(decision.choice(), decision.reason()),
                "%s%n%s".formatted(decision.choice(), decision.reason()));
        return decision;
    }

    private String pushBack(String remediationOptions, WarRoomTimeline timeline) {
        timeline.running(Actor.NEGOTIATION_COMMS, "Comms Agent challenges the remediation on customer impact.");
        AgentOutcome outcome = AgentCalls.withFallback("Comms Agent",
                () -> communication.pushBack(remediationOptions),
                fallbacks::commsPushBack);
        timeline.report(Actor.NEGOTIATION_COMMS, outcome);
        return outcome.output();
    }

    private String rebuttal(String remediationOptions, String commsArgument, WarRoomTimeline timeline) {
        timeline.running(Actor.NEGOTIATION_FIX, "Fix Agent answers the customer-impact objection.");
        AgentOutcome outcome = AgentCalls.withFallback("Fix Agent",
                () -> remediation.negotiate(remediationOptions, commsArgument),
                fallbacks::fixRebuttal);
        timeline.report(Actor.NEGOTIATION_FIX, outcome);
        return outcome.output();
    }
}
