package nl.petereijgermans.warroom.orchestration;

/// Result of one remote agent call.
///
/// @param output the answer to continue the workflow with, never blank
/// @param note   why the answer is degraded, or `null` when the agent answered normally
public record AgentOutcome(String output, String note) {

    public static AgentOutcome answered(String output) {
        return new AgentOutcome(output, null);
    }

    public static AgentOutcome degraded(String output, String note) {
        return new AgentOutcome(output, note);
    }

    public boolean degraded() {
        return note != null;
    }
}
