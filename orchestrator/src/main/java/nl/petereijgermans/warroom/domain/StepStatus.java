package nl.petereijgermans.warroom.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/// Lifecycle state of a single war room step, as rendered by the front end.
public enum StepStatus {

    DISCOVERING,
    RUNNING,
    DONE,
    ESCALATED,
    AGREED,
    NEEDS_REVIEW;

    @JsonValue
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
