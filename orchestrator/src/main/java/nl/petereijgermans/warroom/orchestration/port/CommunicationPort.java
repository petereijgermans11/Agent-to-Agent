package nl.petereijgermans.warroom.orchestration.port;

import nl.petereijgermans.warroom.domain.Decision;

/// Outbound port for the remote Comms Agent.
public interface CommunicationPort {

    String pushBack(String remediationOptions);

    String statusPage(String rootCause, Decision decision);
}
