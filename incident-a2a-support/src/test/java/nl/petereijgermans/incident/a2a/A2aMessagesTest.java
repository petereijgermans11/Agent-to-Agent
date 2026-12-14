package nl.petereijgermans.incident.a2a;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.a2aproject.sdk.spec.DataPart;
import org.a2aproject.sdk.spec.Message;
import org.a2aproject.sdk.spec.Part;
import org.a2aproject.sdk.spec.TextPart;
import org.junit.jupiter.api.Test;

class A2aMessagesTest {

    @Test
    void textOfReturnsEmptyStringForNullMessage() {
        assertThat(A2aMessages.textOf(null)).isEmpty();
    }

    @Test
    void textOfJoinsTextPartsAndIgnoresOtherParts() {
        Message message = message(new TextPart("hello "), new DataPart(Map.of("k", "v")), new TextPart("world"));

        assertThat(A2aMessages.textOf(message)).isEqualTo("hello world");
    }

    @Test
    void splitOnReturnsWholeTextAsHeadWhenMarkerIsAbsent() {
        A2aMessages.Split split = A2aMessages.splitOn("  no marker here  ", "[MARKER]");

        assertThat(split.head()).isEqualTo("no marker here");
        assertThat(split.hasTail()).isFalse();
    }

    @Test
    void splitOnTrimsBothSidesOfTheMarker() {
        A2aMessages.Split split = A2aMessages.splitOn("root cause\n[MARKER]\n decision ", "[MARKER]");

        assertThat(split.head()).isEqualTo("root cause");
        assertThat(split.tail()).isEqualTo("decision");
        assertThat(split.hasTail()).isTrue();
    }

    @Test
    void textPartsNeverProducesANullPayload() {
        assertThat(A2aMessages.textParts(null))
                .singleElement()
                .isInstanceOfSatisfying(TextPart.class, part -> assertThat(part.text()).isEmpty());
    }

    private static Message message(Part<?>... parts) {
        return Message.builder()
                .messageId("test-message")
                .role(Message.Role.ROLE_USER)
                .parts(List.of(parts))
                .build();
    }
}
