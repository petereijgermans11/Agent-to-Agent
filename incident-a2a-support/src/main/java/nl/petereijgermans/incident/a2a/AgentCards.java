package nl.petereijgermans.incident.a2a;

import io.a2a.spec.AgentCapabilities;
import io.a2a.spec.AgentCard;
import io.a2a.spec.AgentSkill;
import java.util.List;

/// Factory for the [AgentCard]s published by the incident agents.
///
/// Centralises the parts that are identical for every agent in this project
/// (protocol version, transport modes, capability flags) so each module only
/// declares what actually makes it unique.
public final class AgentCards {

    private static final String PROTOCOL_VERSION = "0.3.0";
    private static final List<String> TEXT_ONLY = List.of("text");

    private AgentCards() {
    }

    public static AgentCard textAgentCard(String name,
                                          String description,
                                          String url,
                                          String version,
                                          String documentationUrl,
                                          List<AgentSkill> skills) {
        return new AgentCard.Builder()
                .name(name)
                .description(description)
                .url(url)
                .version(version)
                .documentationUrl(documentationUrl)
                .capabilities(new AgentCapabilities.Builder()
                        .streaming(true)
                        .pushNotifications(false)
                        .stateTransitionHistory(false)
                        .build())
                .defaultInputModes(TEXT_ONLY)
                .defaultOutputModes(TEXT_ONLY)
                .skills(skills)
                .protocolVersion(PROTOCOL_VERSION)
                .build();
    }

    public static AgentSkill skill(String id, String name, String description, List<String> tags, List<String> examples) {
        return new AgentSkill.Builder()
                .id(id)
                .name(name)
                .description(description)
                .tags(tags)
                .examples(examples)
                .build();
    }
}
