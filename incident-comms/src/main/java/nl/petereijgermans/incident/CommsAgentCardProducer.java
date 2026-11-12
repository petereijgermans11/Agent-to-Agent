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
public final class CommsAgentCardProducer {

    private final int httpPort;

    public CommsAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Comms Agent")
                .description("Defends the customer promise during remediation and writes the public status page update.")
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
                .skills(Collections.singletonList(new AgentSkill.Builder()
                        .id("notify")
                        .name("Notify stakeholders and publish status")
                        .description("Challenges customer-visible feature loss and publishes the status page update.")
                        .tags(List.of("incident", "communication", "status-page"))
                        .examples(List.of("Publish a status page update for degraded checkout"))
                        .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
