package nl.petereijgermans.warroom.domain;

import com.fasterxml.jackson.annotation.JsonValue;

/// Every participant that can appear on the war room timeline.
///
/// [#id()] is the stable wire identifier shared with the front end, so renaming an
/// enum constant never silently breaks the UI.
public enum Actor {

    MONITORING("Monitoring"),
    TRIAGE_ANALYZE("Triage:analyze_logs"),
    TRIAGE_CORRELATE("Triage:correlate"),
    TRIAGE_ESCALATE("Triage:escalate"),
    SENIOR_DEEP_DEBUG("Senior:deep_debug"),
    FIX_PROPOSE("Fix:propose"),
    NEGOTIATION_COMMS("Negotiation:comms"),
    NEGOTIATION_FIX("Negotiation:fix"),
    NEGOTIATION_AGREED("Negotiation:agreed"),
    COMMS_STATUS_PAGE("Comms:statuspage"),
    RESOLVED("Resolved");

    private final String id;

    Actor(String id) {
        this.id = id;
    }

    @JsonValue
    public String id() {
        return id;
    }
}
