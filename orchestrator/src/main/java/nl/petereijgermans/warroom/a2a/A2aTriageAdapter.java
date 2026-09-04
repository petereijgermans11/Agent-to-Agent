package nl.petereijgermans.warroom.a2a;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.orchestration.port.TriagePort;

@ApplicationScoped
public class A2aTriageAdapter implements TriagePort {

    private final A2aAgentClients clients;
    private final String endpoint;

    public A2aTriageAdapter(A2aAgentClients clients, WarRoomConfig config) {
        this.clients = clients;
        this.endpoint = config.agents().triage();
    }

    @Override
    public String triage(String alert) {
        RemoteAgents.Triage agent = clients.clientFor(endpoint, RemoteAgents.Triage.class, "alert");
        return clients.callWithTimeout("Triage Agent", () -> agent.triageIncident(alert));
    }
}
