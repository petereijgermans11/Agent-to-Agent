package nl.petereijgermans.warroom.orchestration.port;

/// Outbound port for the remote Triage Agent.
public interface TriagePort {

    /// @return the raw `[ANALYSIS]`/`[CORRELATION]` document produced by triage
    String triage(String alert);
}
