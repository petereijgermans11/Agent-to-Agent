package nl.petereijgermans.warroom.orchestration;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import java.time.Instant;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.domain.IncidentEvent;
import nl.petereijgermans.warroom.domain.IncidentReport;
import nl.petereijgermans.warroom.domain.StepStatus;
import nl.petereijgermans.warroom.domain.TriageResult;
import nl.petereijgermans.warroom.orchestration.stage.EscalationStage;
import nl.petereijgermans.warroom.orchestration.stage.NegotiationStage;
import nl.petereijgermans.warroom.orchestration.stage.RemediationStage;
import nl.petereijgermans.warroom.orchestration.stage.StatusPageStage;
import nl.petereijgermans.warroom.orchestration.stage.TriageStage;
import org.jboss.logging.Logger;

/// Drives one incident from alert to status page by chaining the war room stages.
///
/// Contains only the sequencing; every step of actual work lives in its own stage
/// bean.
@ApplicationScoped
public class WarRoomOrchestrator {

    private static final Logger LOG = Logger.getLogger(WarRoomOrchestrator.class);

    private final TriageStage triageStage;
    private final EscalationStage escalationStage;
    private final RemediationStage remediationStage;
    private final NegotiationStage negotiationStage;
    private final StatusPageStage statusPageStage;
    private final ActionLog actionLog;
    private final EndpointDirectory endpointDirectory;

    public WarRoomOrchestrator(TriageStage triageStage,
                               EscalationStage escalationStage,
                               RemediationStage remediationStage,
                               NegotiationStage negotiationStage,
                               StatusPageStage statusPageStage,
                               ActionLog actionLog,
                               EndpointDirectory endpointDirectory) {
        this.triageStage = triageStage;
        this.escalationStage = escalationStage;
        this.remediationStage = remediationStage;
        this.negotiationStage = negotiationStage;
        this.statusPageStage = statusPageStage;
        this.actionLog = actionLog;
        this.endpointDirectory = endpointDirectory;
    }

    /// Runs the full war room workflow, streaming progress into `sink`.
    ///
    /// The method never throws: a failure is reported as [IncidentEvent.Failed] so
    /// the browser always sees a terminal event.
    public void run(String alert, IncidentEventSink sink) {
        WarRoomTimeline timeline = new WarRoomTimeline(sink, endpointDirectory);
        Instant startedAt = Instant.now();
        try {
            IncidentReport report = execute(alert, timeline, startedAt);
            timeline.emit(new IncidentEvent.Report(report));
            timeline.emit(new IncidentEvent.Completed(elapsedSince(startedAt).toSeconds()));
        } catch (RuntimeException e) {
            LOG.error("Incident run failed", e);
            timeline.emit(new IncidentEvent.Failed(
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private IncidentReport execute(String alert, WarRoomTimeline timeline, Instant startedAt) {
        timeline.step(Actor.MONITORING, StepStatus.RUNNING,
                "Anomaly detected. Opening A2A incident task and paging the Triage Agent.", alert);

        TriageResult triage = triageStage.run(alert, timeline);
        EscalationStage.Outcome escalation = escalationStage.run(alert, triage, timeline);

        String remediationOptions = remediationStage.run(escalation.rootCause(), timeline);
        Decision decision = negotiationStage.run(remediationOptions, timeline);
        String statusPage = statusPageStage.run(escalation.rootCause(), decision, timeline);

        Duration elapsed = elapsedSince(startedAt);
        String log = actionLog.render(triage, escalation.escalated(), decision, elapsed);

        timeline.step(Actor.RESOLVED, StepStatus.DONE,
                "Incident closed after %ds. Decision: %s.".formatted(elapsed.toSeconds(), decision.choice()),
                log);

        return new IncidentReport(alert, triage.analysis(), escalation.rootCause(), escalation.escalated(),
                remediationOptions, decision.choice(), decision.reason(), statusPage, log);
    }

    private static Duration elapsedSince(Instant startedAt) {
        return Duration.between(startedAt, Instant.now());
    }
}
