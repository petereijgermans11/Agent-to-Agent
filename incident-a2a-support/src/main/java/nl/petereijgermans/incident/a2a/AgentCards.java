package nl.petereijgermans.incident.a2a;

import java.util.List;
import org.a2aproject.sdk.spec.AgentCapabilities;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.AgentInterface;
import org.a2aproject.sdk.spec.AgentSkill;
import org.a2aproject.sdk.spec.TransportProtocol;

/// Factory for the [AgentCard]s published by the incident agents.
///
/// Centralises the parts that are identical for every agent in this project
/// (transport, capability flags) so each module only declares what actually makes
/// it unique.
public final class AgentCards {

    private static final List<String> TEXT_ONLY = List.of("text");

    private AgentCards() {
    }

    public static AgentCard textAgentCard(String name,
                                          String description,
                                          String url,
                                          String version,
                                          String documentationUrl,
                                          List<AgentSkill> skills) {
        return AgentCard.builder()
                .name(name)
                .description(description)
                .url(url)
                .preferredTransport(TransportProtocol.JSONRPC.asString())
                .supportedInterfaces(List.of(new AgentInterface(TransportProtocol.JSONRPC.asString(), url)))
                .version(version)
                .documentationUrl(documentationUrl)
                .capabilities(AgentCapabilities.builder()
                        .streaming(true)
                        .pushNotifications(false)
                        .build())
                .defaultInputModes(TEXT_ONLY)
                .defaultOutputModes(TEXT_ONLY)
                .skills(skills)
                .build();
    }

    public static AgentSkill skill(String id, String name, String description, List<String> tags, List<String> examples) {
        return AgentSkill.builder()
                .id(id)
                .name(name)
                .description(description)
                .tags(tags)
                .examples(examples)
                .build();
    }
}
