package nl.petereijgermans.warroom.a2a;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.orchestration.port.SeniorEngineerPort;

@ApplicationScoped
public class A2aSeniorEngineerAdapter implements SeniorEngineerPort {

    private final A2aAgentClients clients;
    private final String endpoint;

    public A2aSeniorEngineerAdapter(A2aAgentClients clients, WarRoomConfig config) {
        this.clients = clients;
        this.endpoint = config.agents().senior();
    }

    @Override
    public String deepDebug(String alert, String triageFindings) {
        RemoteAgents.SeniorEngineer agent =
                clients.clientFor(endpoint, RemoteAgents.SeniorEngineer.class, "alert");
        String payload = "%s%n%s%n%s".formatted(alert, IncidentMarkers.TRIAGE_FINDINGS, triageFindings);
        return clients.callWithTimeout("Senior Engineer Agent", () -> agent.deepDebug(payload));
    }
}
