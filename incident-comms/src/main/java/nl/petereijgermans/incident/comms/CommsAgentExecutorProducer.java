package nl.petereijgermans.incident.comms;

import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import nl.petereijgermans.incident.a2a.A2aMessages;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.incident.a2a.SkillAgentExecutor;

/// Exposes the [CommsAgent] skills over A2A.
///
/// A payload containing [IncidentMarkers#STATUS_PAGE] asks for the public status
/// page update, anything else is a negotiation push-back request.
@ApplicationScoped
public class CommsAgentExecutorProducer {

    private static final String UNRECORDED_DECISION = "not recorded";

    @Produces
    @ApplicationScoped
    public AgentExecutor commsAgentExecutor(CommsAgent agent) {
        return new SkillAgentExecutor() {

            @Override
            protected String respond(String input) {
                A2aMessages.Split request = A2aMessages.splitOn(input, IncidentMarkers.STATUS_PAGE);
                if (!request.hasTail()) {
                    return agent.pushBack(input);
                }
                A2aMessages.Split payload = A2aMessages.splitOn(request.tail(), IncidentMarkers.DECISION);
                String decision = payload.hasTail() ? payload.tail() : UNRECORDED_DECISION;
                return agent.writeStatusPage(payload.head(), decision);
            }

            @Override
            protected String agentName() {
                return "Comms Agent";
            }
        };
    }
}
