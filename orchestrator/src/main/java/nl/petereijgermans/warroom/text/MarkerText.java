package nl.petereijgermans.warroom.text;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;

/// Parsing helpers for the marker based mini-format the agents answer in.
///
/// Kept free of any framework dependency so it can be unit tested directly.
public final class MarkerText {

    private static final String ETA_LABEL = "ETA:";

    private MarkerText() {
    }

    /// Extracts the text between `startMarker` and `endMarker`.
    ///
    /// @param endMarker the marker that closes the section, or `null` to read until the end
    /// @return the trimmed section, empty when `startMarker` is absent
    public static String section(String text, String startMarker, String endMarker) {
        if (text == null) {
            return "";
        }
        int start = text.indexOf(startMarker);
        if (start < 0) {
            return "";
        }
        start += startMarker.length();
        int end = text.length();
        if (endMarker != null) {
            int candidate = text.indexOf(endMarker, start);
            if (candidate >= 0) {
                end = candidate;
            }
        }
        return text.substring(start, end).strip();
    }

    /// Reads the value of a `<LABEL>: ROLLBACK|HOTFIX` position line.
    public static Optional<String> valueAfter(String text, String label) {
        if (text == null) {
            return Optional.empty();
        }
        int index = text.toUpperCase(Locale.ROOT).indexOf(label.toUpperCase(Locale.ROOT));
        if (index < 0) {
            return Optional.empty();
        }
        return Optional.of(text.substring(index + label.length()).strip());
    }

    /// Reads the `ETA: <minutes>` value of the section starting at `sectionMarker`.
    public static OptionalInt etaMinutes(String text, String sectionMarker) {
        if (text == null) {
            return OptionalInt.empty();
        }
        int sectionStart = text.indexOf(sectionMarker);
        if (sectionStart < 0) {
            return OptionalInt.empty();
        }
        String section = text.substring(sectionStart);
        int etaIndex = section.toUpperCase(Locale.ROOT).indexOf(ETA_LABEL);
        if (etaIndex < 0) {
            return OptionalInt.empty();
        }
        return firstNumberIn(section.substring(etaIndex + ETA_LABEL.length()));
    }

    /// First non-blank line of `text`, or `fallback` when there is none.
    public static String firstLine(String text, String fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        return text.strip().lines().findFirst().orElse(fallback).strip();
    }

    private static OptionalInt firstNumberIn(String text) {
        StringBuilder digits = new StringBuilder();
        for (char character : text.toCharArray()) {
            if (Character.isDigit(character)) {
                digits.append(character);
            } else if (!digits.isEmpty()) {
                break;
            }
        }
        return digits.isEmpty() ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(digits.toString()));
    }
}
