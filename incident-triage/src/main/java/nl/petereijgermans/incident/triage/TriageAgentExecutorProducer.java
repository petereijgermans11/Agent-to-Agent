package nl.petereijgermans.incident.triage;

import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.incident.a2a.SkillAgentExecutor;

/// Exposes the [TriageAgent] skills over A2A.
@ApplicationScoped
public class TriageAgentExecutorProducer {

    @Produces
    @ApplicationScoped
    public AgentExecutor triageAgentExecutor(TriageAgent agent) {
        return new SkillAgentExecutor() {

            @Override
            protected String respond(String alert) {
                String analysis = agent.analyzeLogs(alert);
                String correlation = agent.correlate(alert, analysis);
                return """
                        %s
                        %s

                        %s
                        %s
                        """.formatted(IncidentMarkers.ANALYSIS, analysis,
                        IncidentMarkers.CORRELATION, correlation);
            }

            @Override
            protected String agentName() {
                return "Triage Agent";
            }
        };
    }
}
