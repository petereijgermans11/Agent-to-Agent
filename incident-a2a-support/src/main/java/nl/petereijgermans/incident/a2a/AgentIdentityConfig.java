package nl.petereijgermans.incident.a2a;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/// Externalised identity of an incident agent, used to build its public agent card.
///
/// Replaces the hard-coded `http://localhost:<port>` strings that used to live in
/// every card producer.
@ConfigMapping(prefix = "incident.agent")
public interface AgentIdentityConfig {

    /// Public base URL other agents use to reach this agent.
    String url();

    /// Version advertised on the agent card.
    @WithDefault("1.0.0")
    String version();

    /// Documentation URL advertised on the agent card.
    @WithDefault("https://a2a-protocol.org/latest/")
    String documentationUrl();
}
