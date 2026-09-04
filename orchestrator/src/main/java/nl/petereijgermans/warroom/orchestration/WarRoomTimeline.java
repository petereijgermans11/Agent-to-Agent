package nl.petereijgermans.warroom.orchestration;

import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.IncidentEvent;
import nl.petereijgermans.warroom.domain.StepStatus;

/// Narrates a single incident run onto an [IncidentEventSink].
///
/// Every stage writes through this object, which keeps endpoint lookup and event
/// construction out of the stage logic.
public final class WarRoomTimeline {

    private final IncidentEventSink sink;
    private final EndpointDirectory directory;

    WarRoomTimeline(IncidentEventSink sink, EndpointDirectory directory) {
        this.sink = sink;
        this.directory = directory;
    }

    public void step(Actor actor, StepStatus status, String message, String response) {
        sink.emit(new IncidentEvent.Step(actor, directory.endpointOf(actor), status, message, response));
    }

    /// Announces that the orchestrator is fetching the agent card of `actor`.
    public void discovering(Actor actor) {
        step(actor, StepStatus.DISCOVERING, "Fetching agent card from " + directory.endpointOf(actor), "");
    }

    public void running(Actor actor, String message) {
        step(actor, StepStatus.RUNNING, message, "");
    }

    public void done(Actor actor, String response) {
        step(actor, StepStatus.DONE, response, response);
    }

    /// Publishes the outcome of a remote call, flagging degraded answers for review.
    public void report(Actor actor, AgentOutcome outcome) {
        if (outcome.degraded()) {
            step(actor, StepStatus.NEEDS_REVIEW, outcome.note(), outcome.output());
        } else {
            done(actor, outcome.output());
        }
    }

    void emit(IncidentEvent event) {
        sink.emit(event);
    }
}
