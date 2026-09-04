package nl.petereijgermans.warroom.a2a;

/// Raised when a remote A2A agent could not produce an answer in time.
public class AgentCallFailedException extends RuntimeException {

    public AgentCallFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
