package nl.petereijgermans.incident.fix;

import org.a2aproject.sdk.server.PublicAgentCard;
import org.a2aproject.sdk.spec.AgentCard;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.List;
import nl.petereijgermans.incident.a2a.AgentCards;
import nl.petereijgermans.incident.a2a.AgentIdentityConfig;

@ApplicationScoped
public class FixAgentCardProducer {

    private final AgentIdentityConfig identity;

    public FixAgentCardProducer(AgentIdentityConfig identity) {
        this.identity = identity;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return AgentCards.textAgentCard(
                "Fix Agent",
                "Proposes a hotfix or a rollback for the diagnosed incident and defends the fastest recovery path.",
                identity.url(),
                identity.version(),
                identity.documentationUrl(),
                List.of(
                        AgentCards.skill(
                                "propose_fix",
                                "Propose a hotfix",
                                "Suggests a forward fix with an estimated time to recovery and its risk.",
                                List.of("incident", "hotfix", "remediation"),
                                List.of("Raise connection pool size and redeploy checkout-api")),
                        AgentCards.skill(
                                "propose_rollback",
                                "Propose a rollback",
                                "Suggests reverting to the last healthy release, trading feature loss for speed.",
                                List.of("incident", "rollback", "remediation"),
                                List.of("Roll back release 2026.9.4 to restore service in three minutes"))));
    }
}
