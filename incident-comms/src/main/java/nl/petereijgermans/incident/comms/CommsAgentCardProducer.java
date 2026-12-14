package nl.petereijgermans.incident.comms;

import org.a2aproject.sdk.server.PublicAgentCard;
import org.a2aproject.sdk.spec.AgentCard;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.List;
import nl.petereijgermans.incident.a2a.AgentCards;
import nl.petereijgermans.incident.a2a.AgentIdentityConfig;

@ApplicationScoped
public class CommsAgentCardProducer {

    private final AgentIdentityConfig identity;

    public CommsAgentCardProducer(AgentIdentityConfig identity) {
        this.identity = identity;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return AgentCards.textAgentCard(
                "Comms Agent",
                "Defends the customer promise during remediation and writes the public status page update.",
                identity.url(),
                identity.version(),
                identity.documentationUrl(),
                List.of(AgentCards.skill(
                        "notify",
                        "Notify stakeholders and publish status",
                        "Challenges customer-visible feature loss and publishes the status page update.",
                        List.of("incident", "communication", "status-page"),
                        List.of("Publish a status page update for degraded checkout"))));
    }
}
