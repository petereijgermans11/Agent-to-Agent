package nl.petereijgermans.warroom.domain;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/// Everything the orchestrator can push over the incident SSE stream.
///
/// Serialised with an explicit `type` discriminator so the browser can narrow the
/// union without guessing on the payload shape.
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = IncidentEvent.Step.class, name = "step"),
        @JsonSubTypes.Type(value = IncidentEvent.Report.class, name = "report"),
        @JsonSubTypes.Type(value = IncidentEvent.Completed.class, name = "completed"),
        @JsonSubTypes.Type(value = IncidentEvent.Failed.class, name = "failed")
})
public sealed interface IncidentEvent {

    /// One agent moving through one step of the war room timeline.
    record Step(Actor actor, String endpoint, StepStatus status, String message, String response)
            implements IncidentEvent {
    }

    /// The completed incident report.
    record Report(IncidentReport report) implements IncidentEvent {
    }

    /// Terminal event for a successful run.
    record Completed(long elapsedSeconds) implements IncidentEvent {
    }

    /// Terminal event for a run that could not be finished.
    record Failed(String message) implements IncidentEvent {
    }
}
