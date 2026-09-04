package nl.petereijgermans.warroom.domain;

import java.util.Locale;
import java.util.Optional;

/// The two competing remediation strategies the agents negotiate about.
public enum RemediationChoice {

    ROLLBACK,
    HOTFIX;

    /// Finds the first choice mentioned in `text`, scanning left to right.
    public static Optional<RemediationChoice> firstMentionedIn(String text) {
        if (text == null) {
            return Optional.empty();
        }
        String upper = text.toUpperCase(Locale.ROOT);
        int rollback = upper.indexOf(ROLLBACK.name());
        int hotfix = upper.indexOf(HOTFIX.name());
        if (rollback < 0 && hotfix < 0) {
            return Optional.empty();
        }
        if (rollback < 0) {
            return Optional.of(HOTFIX);
        }
        if (hotfix < 0) {
            return Optional.of(ROLLBACK);
        }
        return Optional.of(rollback < hotfix ? ROLLBACK : HOTFIX);
    }
}
