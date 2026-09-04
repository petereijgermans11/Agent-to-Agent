package nl.petereijgermans.warroom.a2a;

import jakarta.enterprise.context.ApplicationScoped;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.orchestration.port.CommunicationPort;

@ApplicationScoped
public class A2aCommunicationAdapter implements CommunicationPort {

    private static final String AGENT_LABEL = "Comms Agent";

    private final A2aAgentClients clients;
    private final String endpoint;

    public A2aCommunicationAdapter(A2aAgentClients clients, WarRoomConfig config) {
        this.clients = clients;
        this.endpoint = config.agents().comms();
    }

    @Override
    public String pushBack(String remediationOptions) {
        RemoteAgents.Comms agent = commsAgent();
        return clients.callWithTimeout(AGENT_LABEL, () -> agent.notifyStakeholders(remediationOptions));
    }

    @Override
    public String statusPage(String rootCause, Decision decision) {
        RemoteAgents.Comms agent = commsAgent();
        String payload = "%s%n%s%n%s%n%s - %s".formatted(
                IncidentMarkers.STATUS_PAGE, rootCause,
                IncidentMarkers.DECISION, decision.choice(), decision.reason());
        return clients.callWithTimeout(AGENT_LABEL, () -> agent.notifyStakeholders(payload));
    }

    private RemoteAgents.Comms commsAgent() {
        return clients.clientFor(endpoint, RemoteAgents.Comms.class, "options");
    }
}
