package nl.petereijgermans.warroom.domain;

/// Output of the triage stage: the raw log analysis and the correlated root cause.
public record TriageResult(String analysis, String correlation) {
}
