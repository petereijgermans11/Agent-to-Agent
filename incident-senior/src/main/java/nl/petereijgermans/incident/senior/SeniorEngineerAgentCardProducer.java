package nl.petereijgermans.incident.senior;

import org.a2aproject.sdk.server.PublicAgentCard;
import org.a2aproject.sdk.spec.AgentCard;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.List;
import nl.petereijgermans.incident.a2a.AgentCards;
import nl.petereijgermans.incident.a2a.AgentIdentityConfig;

@ApplicationScoped
public class SeniorEngineerAgentCardProducer {

    private final AgentIdentityConfig identity;

    public SeniorEngineerAgentCardProducer(AgentIdentityConfig identity) {
        this.identity = identity;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return AgentCards.textAgentCard(
                "Senior Engineer Agent",
                "Escalation tier that deep-debugs incidents Triage cannot classify.",
                identity.url(),
                identity.version(),
                identity.documentationUrl(),
                List.of(AgentCards.skill(
                        "deep_debug",
                        "Deep debug an unknown failure pattern",
                        "Analyzes race conditions, retry storms and other patterns outside the Triage playbook.",
                        List.of("incident", "deep-debug", "escalation"),
                        List.of("Intermittent duplicate writes under concurrent retries"))));
    }
}
