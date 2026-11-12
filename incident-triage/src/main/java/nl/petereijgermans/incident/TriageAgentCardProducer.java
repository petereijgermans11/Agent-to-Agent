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
public final class TriageAgentCardProducer {

    private final int httpPort;

    public TriageAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Triage Agent")
                .description("Analyzes incident logs and metrics, then correlates them into a root cause.")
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
                                .id("analyze_logs")
                                .name("Analyze logs and metrics")
                                .description("Reads the alert payload and extracts the failing service, metric and blast radius.")
                                .tags(List.of("incident", "logs", "metrics"))
                                .examples(List.of("Error rate on checkout-api jumped from 0.2% to 46%"))
                                .build(),
                        new AgentSkill.Builder()
                                .id("correlate")
                                .name("Correlate signals into a root cause")
                                .description("Turns the log analysis into a single root cause with a confidence level and pattern label.")
                                .tags(List.of("incident", "root-cause", "correlation"))
                                .examples(List.of("Correlate error spike with database connection pool saturation"))
                                .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
