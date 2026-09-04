package nl.petereijgermans.warroom.orchestration;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.domain.TriageResult;
import nl.petereijgermans.warroom.text.MarkerText;

/// Renders the post-incident action log that closes every run.
@ApplicationScoped
public class ActionLog {

    public String render(TriageResult triage, boolean escalated, Decision decision, Duration elapsed) {
        return """
                1. Monitoring Agent opened the incident task from the alert payload.
                2. Triage Agent ran analyze_logs and correlate.
                3. Escalation to Senior Engineer (deep_debug): %s
                4. Fix Agent proposed rollback and hotfix options.
                5. Comms Agent challenged the customer impact.
                6. War room decision: %s (%s)
                7. Comms Agent published the status page update.
                Time to resolution: %ds
                Triage headline: %s
                """.formatted(
                escalated ? "yes" : "no",
                decision.choice(),
                decision.reason(),
                elapsed.toSeconds(),
                MarkerText.firstLine(triage.correlation(), "not recorded"));
    }
}
