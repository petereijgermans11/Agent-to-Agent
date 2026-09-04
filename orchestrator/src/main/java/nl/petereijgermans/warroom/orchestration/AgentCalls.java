package nl.petereijgermans.warroom.orchestration;

import java.util.function.Supplier;
import org.jboss.logging.Logger;

/// Applies the war room resilience rule to a remote agent call: a failed, timed out
/// or empty answer is replaced by a deterministic fallback and flagged for review.
public final class AgentCalls {

    private static final Logger LOG = Logger.getLogger(AgentCalls.class);

    private AgentCalls() {
    }

    public static AgentOutcome withFallback(String agentLabel, Supplier<String> call, Supplier<String> fallback) {
        try {
            String output = call.get();
            if (output == null || output.isBlank()) {
                return AgentOutcome.degraded(fallback.get(),
                        agentLabel + " returned empty output. Applied deterministic fallback.");
            }
            return AgentOutcome.answered(output);
        } catch (RuntimeException e) {
            LOG.warnf(e, "%s failed, applying deterministic fallback", agentLabel);
            return AgentOutcome.degraded(fallback.get(),
                    "%s failed: %s. Applied deterministic fallback.".formatted(agentLabel, e.getMessage()));
        }
    }
}
