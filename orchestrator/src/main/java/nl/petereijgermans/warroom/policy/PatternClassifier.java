package nl.petereijgermans.warroom.policy;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Locale;
import java.util.Set;

/// Decides whether the triage correlation matches a pattern from the playbook.
///
/// An unrecognised pattern is what triggers the escalation to the Senior Engineer
/// Agent, so this rule lives in its own testable bean.
@ApplicationScoped
public class PatternClassifier {

    private static final Set<String> KNOWN_PATTERN_KEYWORDS =
            Set.of("pool", "timeout", "memory", "disk", "deploy");

    private static final Set<String> EXPLICIT_ESCALATION_MARKERS =
            Set.of("pattern: unknown", "confidence: low");

    public boolean isUnknownPattern(String correlation) {
        if (correlation == null || correlation.isBlank()) {
            return true;
        }
        String normalized = correlation.toLowerCase(Locale.ROOT);
        if (EXPLICIT_ESCALATION_MARKERS.stream().anyMatch(normalized::contains)) {
            return true;
        }
        return KNOWN_PATTERN_KEYWORDS.stream().noneMatch(normalized::contains);
    }
}
