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
public final class SeniorEngineerAgentCardProducer {

    private final int httpPort;

    public SeniorEngineerAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Senior Engineer Agent")
                .description("Escalation tier that deep-debugs incidents Triage cannot classify.")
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
                        .id("deep_debug")
                        .name("Deep debug an unknown failure pattern")
                        .description("Analyzes race conditions, retry storms and other patterns outside the Triage playbook.")
                        .tags(List.of("incident", "deep-debug", "escalation"))
                        .examples(List.of("Intermittent duplicate writes under concurrent retries"))
                        .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
