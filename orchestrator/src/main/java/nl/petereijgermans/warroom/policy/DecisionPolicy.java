package nl.petereijgermans.warroom.policy;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Optional;
import java.util.OptionalInt;
import nl.petereijgermans.incident.a2a.IncidentMarkers;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.domain.RemediationChoice;
import nl.petereijgermans.warroom.text.MarkerText;

/// Resolves the negotiation between the Fix Agent and the Comms Agent into a single
/// decision.
///
/// When both agents agree their shared position wins. When they disagree the
/// downtime budget breaks the tie.
@ApplicationScoped
public class DecisionPolicy {

    private static final String FIX_POSITION_LABEL = "FIX POSITION:";
    private static final String COMMS_POSITION_LABEL = "COMMS POSITION:";

    private final int downtimeBudgetMinutes;

    @Inject
    public DecisionPolicy(WarRoomConfig config) {
        this(config.downtimeBudgetMinutes());
    }

    public DecisionPolicy(int downtimeBudgetMinutes) {
        this.downtimeBudgetMinutes = downtimeBudgetMinutes;
    }

    public Decision decide(String remediationOptions, String commsArgument, String fixReply) {
        Optional<RemediationChoice> fixPosition = positionIn(fixReply, FIX_POSITION_LABEL);
        Optional<RemediationChoice> commsPosition = positionIn(commsArgument, COMMS_POSITION_LABEL);

        if (fixPosition.isPresent() && fixPosition.equals(commsPosition)) {
            return new Decision(fixPosition.get(),
                    "Both agents converged on the same option, so no tie-break rule was needed.");
        }

        OptionalInt hotfixEta = MarkerText.etaMinutes(remediationOptions, IncidentMarkers.HOTFIX);
        if (hotfixEta.isPresent() && hotfixEta.getAsInt() > downtimeBudgetMinutes) {
            return new Decision(RemediationChoice.ROLLBACK,
                    "Agents disagreed. Hotfix ETA of %d min exceeds the %d min downtime budget, so the war room rule picks rollback."
                            .formatted(hotfixEta.getAsInt(), downtimeBudgetMinutes));
        }
        if (hotfixEta.isEmpty()) {
            return new Decision(RemediationChoice.ROLLBACK,
                    "Agents disagreed and no hotfix ETA was published, so the war room falls back to the reversible option.");
        }
        return new Decision(RemediationChoice.HOTFIX,
                "Agents disagreed. Hotfix fits inside the %d min downtime budget, so the customer-facing feature is preserved."
                        .formatted(downtimeBudgetMinutes));
    }

    private static Optional<RemediationChoice> positionIn(String text, String label) {
        return MarkerText.valueAfter(text, label).flatMap(RemediationChoice::firstMentionedIn);
    }
}
