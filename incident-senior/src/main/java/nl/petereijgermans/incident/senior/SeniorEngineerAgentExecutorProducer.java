package nl.petereijgermans.incident.senior;

import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import nl.petereijgermans.incident.a2a.A2aMessages;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.incident.a2a.SkillAgentExecutor;

/// Exposes the [SeniorEngineerAgent] deep debug skill over A2A.
@ApplicationScoped
public class SeniorEngineerAgentExecutorProducer {

    private static final String NO_TRIAGE_FINDINGS = "no triage findings supplied";

    @Produces
    @ApplicationScoped
    public AgentExecutor seniorEngineerAgentExecutor(SeniorEngineerAgent agent) {
        return new SkillAgentExecutor() {

            @Override
            protected String respond(String input) {
                A2aMessages.Split split = A2aMessages.splitOn(input, IncidentMarkers.TRIAGE_FINDINGS);
                return agent.deepDebug(split.head(), split.hasTail() ? split.tail() : NO_TRIAGE_FINDINGS);
            }

            @Override
            protected String agentName() {
                return "Senior Engineer Agent";
            }
        };
    }
}
