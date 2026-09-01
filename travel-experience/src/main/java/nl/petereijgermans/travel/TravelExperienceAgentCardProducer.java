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
public final class TravelExperienceAgentCardProducer {

    private static final String TAG_TRAVEL = "travel";
    private final int httpPort;

    public TravelExperienceAgentCardProducer(@ConfigProperty(name = "quarkus.http.port") int httpPort) {
        this.httpPort = httpPort;
    }

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return new AgentCard.Builder()
                .name("Travel Experience Agent")
                .description("Suggests events, venues and itinerary details for the requested trip.")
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
                                .id("travel-experience")
                                .name("Plans full experience flow")
                                .description("Runs brief, events and itinerary planning as one coordinated flow.")
                                .tags(List.of(TAG_TRAVEL, "experience", "events", "itinerary"))
                                .examples(List.of("Plan the full experience flow for a conference trip"))
                                .build(),
                        new AgentSkill.Builder()
                                .id("experience-brief")
                                .name("Creates destination brief")
                                .description("Creates a concise experience brief with neighborhoods and vibe.")
                                .tags(List.of(TAG_TRAVEL, "experience", "brief"))
                                .examples(List.of("Create an experience brief for a New York conference trip"))
                                .build(),
                        new AgentSkill.Builder()
                                .id("experience-events")
                                .name("Suggests events")
                                .description("Suggests food events, live music and cinema options.")
                                .tags(List.of(TAG_TRAVEL, "events", "music", "cinema"))
                                .examples(List.of("Suggest a food event and live music evening"))
                                .build(),
                        new AgentSkill.Builder()
                                .id("experience-itinerary")
                                .name("Builds itinerary")
                                .description("Builds a day-by-day itinerary from brief and events.")
                                .tags(List.of(TAG_TRAVEL, "itinerary"))
                                .examples(List.of("Build a 4-day itinerary from the selected events"))
                                .build()))
                .protocolVersion("0.3.0")
                .build();
    }
}
