package nl.petereijgermans.incident.triage;

import org.a2aproject.sdk.server.PublicAgentCard;
import org.a2aproject.sdk.spec.AgentCard;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.List;
import nl.petereijgermans.incident.a2a.AgentCards;
import nl.petereijgermans.incident.a2a.AgentIdentityConfig;

@ApplicationScoped
public class TriageAgentCardProducer {

    private final AgentIdentityConfig identity;

    public TriageAgentCardProducer(AgentIdentityConfig identity) {
        this.identity = identity;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return AgentCards.textAgentCard(
                "Triage Agent",
                "Analyzes incident logs and metrics, then correlates them into a root cause.",
                identity.url(),
                identity.version(),
                identity.documentationUrl(),
                List.of(
                        AgentCards.skill(
                                "analyze_logs",
                                "Analyze logs and metrics",
                                "Reads the alert payload and extracts the failing service, metric and blast radius.",
                                List.of("incident", "logs", "metrics"),
                                List.of("Error rate on checkout-api jumped from 0.2% to 46%")),
                        AgentCards.skill(
                                "correlate",
                                "Correlate signals into a root cause",
                                "Turns the log analysis into a single root cause with a confidence level and pattern label.",
                                List.of("incident", "root-cause", "correlation"),
                                List.of("Correlate error spike with database connection pool saturation"))));
    }
}
