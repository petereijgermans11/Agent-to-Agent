package nl.petereijgermans.travel;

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
public final class TravelResearchAgentCardProducer {

    private final int httpPort;

    public TravelResearchAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Travel Research Agent")
                .description("Finds travel requirements, flights and hotels for the requested destination.")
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
                        .id("travel-research")
                        .name("Analyzes trip and finds flights and hotels")
                        .description("Extracts the request, suggests flights and recommends hotels.")
                        .tags(List.of("travel", "flights", "hotels"))
                        .examples(List.of("Plan a 4-day New York conference trip in September"))
                        .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
