package nl.petereijgermans.warroom.domain;

/// Final, customer- and engineer-facing summary of one incident run.
public record IncidentReport(
        String alert,
        String triageAnalysis,
        String rootCause,
        boolean escalated,
        String remediationOptions,
        RemediationChoice decision,
        String decisionReason,
        String statusPage,
        String actionLog) {
}
