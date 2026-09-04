package nl.petereijgermans.warroom.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PatternClassifierTest {

    private final PatternClassifier classifier = new PatternClassifier();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "PATTERN: unknown", "CONFIDENCE: low", "ROOT CAUSE: something odd"})
    void escalatesWhenThePatternIsNotInThePlaybook(String correlation) {
        assertThat(classifier.isUnknownPattern(correlation)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "PATTERN: connection-pool",
            "PATTERN: timeout",
            "PATTERN: out-of-memory",
            "PATTERN: disk",
            "PATTERN: bad-deploy"})
    void doesNotEscalateForKnownPatterns(String correlation) {
        assertThat(classifier.isUnknownPattern(correlation)).isFalse();
    }

    @Test
    void lowConfidenceEscalatesEvenForAKnownPattern() {
        assertThat(classifier.isUnknownPattern("PATTERN: connection-pool\nCONFIDENCE: low")).isTrue();
    }
}
