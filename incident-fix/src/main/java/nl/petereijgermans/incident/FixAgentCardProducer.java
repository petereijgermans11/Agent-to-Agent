package nl.petereijgermans.incident;

import io.a2a.server.PublicAgentCard;
import io.a2a.spec.AgentCapabilities;
import io.a2a.spec.AgentCard;
import io.a2a.spec.AgentSkill;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.Collections;
import java.util.List;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public final class FixAgentCardProducer {

    private final int httpPort;

    public FixAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Fix Agent")
                .description("Proposes a hotfix or a rollback for the diagnosed incident and defends the fastest recovery path.")
                .url("http://localhost:" + httpPort)
                .version("1.0.0")
                .documentationUrl("http://example.com/docs")
                .capabilities(new AgentCapabilities.Builder()
                        .streaming(true)
                        .pushNotifications(false)
                        .stateTransitionHistory(false)
                        .build())
                .defaultInputModes(Collections.singletonList("text"))
                .defaultOutputModes(Collections.singletonList("text"))
                .skills(List.of(
                        new AgentSkill.Builder()
                                .id("propose_fix")
                                .name("Propose a hotfix")
                                .description("Suggests a forward fix with an estimated time to recovery and its risk.")
                                .tags(List.of("incident", "hotfix", "remediation"))
                                .examples(List.of("Raise connection pool size and redeploy checkout-api"))
                                .build(),
                        new AgentSkill.Builder()
                                .id("propose_rollback")
                                .name("Propose a rollback")
                                .description("Suggests reverting to the last healthy release, trading feature loss for speed.")
                                .tags(List.of("incident", "rollback", "remediation"))
                                .examples(List.of("Roll back release 2026.9.4 to restore service in three minutes"))
                                .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
