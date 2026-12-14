package nl.petereijgermans.incident.fix;

import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import nl.petereijgermans.incident.a2a.A2aMessages;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.incident.a2a.SkillAgentExecutor;

/// Exposes the [FixAgent] skills over A2A.
///
/// A payload containing [IncidentMarkers#COMMS_PUSHBACK] is a negotiation round,
/// anything else is an initial remediation request.
@ApplicationScoped
public class FixAgentExecutorProducer {

    @Produces
    @ApplicationScoped
    public AgentExecutor fixAgentExecutor(FixAgent agent) {
        return new SkillAgentExecutor() {

            @Override
            protected String respond(String input) {
                A2aMessages.Split split = A2aMessages.splitOn(input, IncidentMarkers.COMMS_PUSHBACK);
                return split.hasTail()
                        ? agent.negotiate(split.head(), split.tail())
                        : agent.proposeOptions(split.head());
            }

            @Override
            protected String agentName() {
                return "Fix Agent";
            }
        };
    }
}
