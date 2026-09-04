package nl.petereijgermans.warroom.orchestration;

import nl.petereijgermans.warroom.domain.IncidentEvent;

/// Destination for everything the orchestrator wants to publish while a run is in
/// progress.
///
/// Keeping this an interface decouples the orchestration from the SSE transport and
/// makes the stages trivially testable.
@FunctionalInterface
public interface IncidentEventSink {

    void emit(IncidentEvent event);
}
