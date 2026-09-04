package nl.petereijgermans.warroom.orchestration.port;

/// Outbound port for the remote Senior Engineer Agent.
public interface SeniorEngineerPort {

    String deepDebug(String alert, String triageFindings);
}
