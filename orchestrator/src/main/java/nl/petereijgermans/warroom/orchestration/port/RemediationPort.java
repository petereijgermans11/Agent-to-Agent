package nl.petereijgermans.warroom.orchestration.port;

/// Outbound port for the remote Fix Agent.
public interface RemediationPort {

    String proposeOptions(String rootCause);

    String negotiate(String remediationOptions, String commsPushBack);
}
