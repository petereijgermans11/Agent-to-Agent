package nl.petereijgermans.warroom.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class MarkerTextTest {

    private static final String DOCUMENT = """
            [ANALYSIS]
            error rate spiked

            [CORRELATION]
            ROOT CAUSE: pool saturation
            """;

    @Test
    void readsTheSectionBetweenTwoMarkers() {
        assertThat(MarkerText.section(DOCUMENT, "[ANALYSIS]", "[CORRELATION]")).isEqualTo("error rate spiked");
    }

    @Test
    void readsTheLastSectionWhenNoEndMarkerIsGiven() {
        assertThat(MarkerText.section(DOCUMENT, "[CORRELATION]", null)).isEqualTo("ROOT CAUSE: pool saturation");
    }

    @Test
    void returnsEmptyStringForAMissingMarker() {
        assertThat(MarkerText.section(DOCUMENT, "[MISSING]", null)).isEmpty();
        assertThat(MarkerText.section(null, "[ANALYSIS]", null)).isEmpty();
    }

    @Test
    void readsTheEtaOfTheRequestedSectionOnly() {
        String options = "[ROLLBACK]\nETA: 3\n\n[HOTFIX]\nETA: 12\n";

        assertThat(MarkerText.etaMinutes(options, "[HOTFIX]")).hasValue(12);
        assertThat(MarkerText.etaMinutes(options, "[ROLLBACK]")).hasValue(3);
        assertThat(MarkerText.etaMinutes(options, "[MISSING]")).isEmpty();
        assertThat(MarkerText.etaMinutes("[HOTFIX]\nno eta here", "[HOTFIX]")).isEqualTo(OptionalInt.empty());
    }

    @Test
    void readsTheValueAfterALabel() {
        assertThat(MarkerText.valueAfter("FIX POSITION: ROLLBACK", "fix position:")).hasValue("ROLLBACK");
        assertThat(MarkerText.valueAfter("nothing here", "FIX POSITION:")).isEmpty();
    }

    @Test
    void firstLineFallsBackWhenThereIsNoContent() {
        assertThat(MarkerText.firstLine("  first\nsecond", "none")).isEqualTo("first");
        assertThat(MarkerText.firstLine("   ", "none")).isEqualTo("none");
    }
}
