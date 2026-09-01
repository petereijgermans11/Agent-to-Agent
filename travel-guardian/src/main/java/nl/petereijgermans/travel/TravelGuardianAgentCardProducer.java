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
public final class TravelGuardianAgentCardProducer {

    private final int httpPort;

    public TravelGuardianAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Travel Guardian Agent")
                .description("Validates the travel plan against budget and feasibility.")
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
                        .id("travel-guardian")
                        .name("Checks budget and suggests fixes")
                        .description("Approves the plan or proposes cheaper alternatives.")
                        .tags(List.of("travel", "budget", "validation"))
                        .examples(List.of("Check whether the travel plan fits the 1900 EUR budget"))
                        .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
