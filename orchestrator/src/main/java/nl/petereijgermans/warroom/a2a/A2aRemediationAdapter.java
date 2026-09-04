package nl.petereijgermans.warroom.a2a;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.orchestration.port.RemediationPort;

@ApplicationScoped
public class A2aRemediationAdapter implements RemediationPort {

    private static final String AGENT_LABEL = "Fix Agent";

    private final A2aAgentClients clients;
    private final String endpoint;

    public A2aRemediationAdapter(A2aAgentClients clients, WarRoomConfig config) {
        this.clients = clients;
        this.endpoint = config.agents().fix();
    }

    @Override
    public String proposeOptions(String rootCause) {
        RemoteAgents.Fix agent = fixAgent();
        return clients.callWithTimeout(AGENT_LABEL, () -> agent.proposeRemediation(rootCause));
    }

    @Override
    public String negotiate(String remediationOptions, String commsPushBack) {
        RemoteAgents.Fix agent = fixAgent();
        String payload = "%s%n%s%n%s".formatted(remediationOptions, IncidentMarkers.COMMS_PUSHBACK, commsPushBack);
        return clients.callWithTimeout(AGENT_LABEL, () -> agent.proposeRemediation(payload));
    }

    private RemoteAgents.Fix fixAgent() {
        return clients.clientFor(endpoint, RemoteAgents.Fix.class, "rootCause");
    }
}
