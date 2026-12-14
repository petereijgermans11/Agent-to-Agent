package nl.petereijgermans.incident.a2a;

import java.util.List;
import java.util.stream.Collectors;
import org.a2aproject.sdk.spec.Message;
import org.a2aproject.sdk.spec.Part;
import org.a2aproject.sdk.spec.TextPart;

/// Utilities for reading the payload of an inbound A2A [Message].
public final class A2aMessages {

    private A2aMessages() {
    }

    /// Concatenates every [TextPart] of the message, ignoring non-text parts.
    ///
    /// @param message the inbound message, may be `null`
    /// @return the joined text, never `null`
    public static String textOf(Message message) {
        if (message == null || message.parts() == null) {
            return "";
        }
        return message.parts().stream()
                .filter(TextPart.class::isInstance)
                .map(TextPart.class::cast)
                .map(TextPart::text)
                .filter(text -> text != null && !text.isEmpty())
                .collect(Collectors.joining());
    }

    /// Splits `text` on the first occurrence of `marker`.
    ///
    /// @return the head and tail, both trimmed; the tail is empty when the marker is absent
    public static Split splitOn(String text, String marker) {
        if (text == null) {
            return new Split("", "");
        }
        int index = text.indexOf(marker);
        if (index < 0) {
            return new Split(text.strip(), "");
        }
        return new Split(text.substring(0, index).strip(), text.substring(index + marker.length()).strip());
    }

    /// Wraps a plain string as the single text part of an artifact payload.
    public static List<Part<?>> textParts(String text) {
        return List.of(new TextPart(text == null ? "" : text));
    }

    /// Result of [#splitOn(String, String)].
    public record Split(String head, String tail) {

        public boolean hasTail() {
            return !tail.isBlank();
        }
    }
}
