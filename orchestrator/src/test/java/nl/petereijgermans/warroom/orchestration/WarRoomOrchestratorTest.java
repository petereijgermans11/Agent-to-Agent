package nl.petereijgermans.warroom.orchestration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.domain.Actor;
import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.domain.IncidentEvent;
import nl.petereijgermans.warroom.domain.RemediationChoice;
import nl.petereijgermans.warroom.fallback.FallbackResponses;
import nl.petereijgermans.warroom.orchestration.port.CommunicationPort;
import nl.petereijgermans.warroom.orchestration.port.RemediationPort;
import nl.petereijgermans.warroom.orchestration.port.SeniorEngineerPort;
import nl.petereijgermans.warroom.orchestration.port.TriagePort;
import nl.petereijgermans.warroom.orchestration.stage.EscalationStage;
import nl.petereijgermans.warroom.orchestration.stage.NegotiationStage;
import nl.petereijgermans.warroom.orchestration.stage.RemediationStage;
import nl.petereijgermans.warroom.orchestration.stage.StatusPageStage;
import nl.petereijgermans.warroom.orchestration.stage.TriageStage;
import nl.petereijgermans.warroom.policy.DecisionPolicy;
import nl.petereijgermans.warroom.policy.PatternClassifier;
import org.junit.jupiter.api.Test;

/// Exercises the full stage chain against in-memory agents, without CDI or HTTP.
class WarRoomOrchestratorTest {

    private static final String KNOWN_PATTERN_ALERT = "HikariPool-1 connection pool exhausted on checkout-api";
    private static final String UNKNOWN_PATTERN_ALERT = "customers see each other's profile data";

    private final FallbackResponses fallbacks = new FallbackResponses();
    private final RecordingSink sink = new RecordingSink();

    @Test
    void completesWithoutEscalationWhenTriageRecognisesThePattern() {
        StubTriage triage = new StubTriage("""
                [ANALYSIS]
                error rate spiked on checkout-api

                [CORRELATION]
                ROOT CAUSE: connection pool saturation
                CONFIDENCE: high
                PATTERN: connection-pool
                """);

        orchestrator(triage, new StubSenior()).run(KNOWN_PATTERN_ALERT, sink);

        assertThat(sink.actors()).doesNotContain(Actor.TRIAGE_ESCALATE, Actor.SENIOR_DEEP_DEBUG);
        assertThat(sink.report().escalated()).isFalse();
        assertThat(sink.report().rootCause()).contains("connection pool saturation");
        assertThat(sink.events()).last().isInstanceOf(IncidentEvent.Completed.class);
    }

    @Test
    void escalatesToTheSeniorEngineerWhenThePatternIsUnknown() {
        StubTriage triage = new StubTriage("""
                [ANALYSIS]
                no exceptions logged

                [CORRELATION]
                ROOT CAUSE: unclear
                CONFIDENCE: low
                PATTERN: unknown
                """);
        StubSenior senior = new StubSenior("ROOT CAUSE: cache key collision\nPATTERN: cache-stampede");

        orchestrator(triage, senior).run(UNKNOWN_PATTERN_ALERT, sink);

        assertThat(sink.actors()).contains(Actor.TRIAGE_ESCALATE, Actor.SENIOR_DEEP_DEBUG);
        assertThat(sink.report().escalated()).isTrue();
        assertThat(sink.report().rootCause()).contains("cache key collision");
        assertThat(senior.receivedTriageFindings).contains("no exceptions logged");
    }

    @Test
    void survivesAnUnreachableTriageAgentByFallingBackAndFlaggingTheStep() {
        StubTriage triage = new StubTriage(new IllegalStateException("connection refused"));

        orchestrator(triage, new StubSenior()).run(KNOWN_PATTERN_ALERT, sink);

        assertThat(sink.stepsFor(Actor.TRIAGE_ANALYZE))
                .anySatisfy(step -> assertThat(step.message()).contains("connection refused"));
        assertThat(sink.report()).isNotNull();
        assertThat(sink.events()).last().isInstanceOf(IncidentEvent.Completed.class);
    }

    @Test
    void alwaysPublishesADecisionAndAStatusPage() {
        orchestrator(new StubTriage("PATTERN: timeout"), new StubSenior()).run(KNOWN_PATTERN_ALERT, sink);

        assertThat(sink.report().decision()).isIn(RemediationChoice.ROLLBACK, RemediationChoice.HOTFIX);
        assertThat(sink.report().statusPage()).contains("TITLE:");
        assertThat(sink.report().actionLog()).contains("Time to resolution:");
    }

    private WarRoomOrchestrator orchestrator(TriagePort triage, SeniorEngineerPort senior) {
        RemediationPort remediation = new StubRemediation();
        CommunicationPort communication = new StubCommunication();
        DecisionPolicy policy = new DecisionPolicy(5);
        return new WarRoomOrchestrator(
                new TriageStage(triage, fallbacks),
                new EscalationStage(senior, new PatternClassifier(), fallbacks),
                new RemediationStage(remediation, fallbacks),
                new NegotiationStage(communication, remediation, policy, fallbacks),
                new StatusPageStage(communication, fallbacks),
                new ActionLog(),
                new EndpointDirectory(new TestConfig()));
    }

    private static final class RecordingSink implements IncidentEventSink {

        private final List<IncidentEvent> events = new ArrayList<>();

        @Override
        public void emit(IncidentEvent event) {
            events.add(event);
        }

        List<IncidentEvent> events() {
            return events;
        }

        List<IncidentEvent.Step> steps() {
            return events.stream().filter(IncidentEvent.Step.class::isInstance)
                    .map(IncidentEvent.Step.class::cast).toList();
        }

        List<IncidentEvent.Step> stepsFor(Actor actor) {
            return steps().stream().filter(step -> step.actor() == actor).toList();
        }

        List<Actor> actors() {
            return steps().stream().map(IncidentEvent.Step::actor).distinct().toList();
        }

        nl.petereijgermans.warroom.domain.IncidentReport report() {
            return events.stream().filter(IncidentEvent.Report.class::isInstance)
                    .map(IncidentEvent.Report.class::cast)
                    .map(IncidentEvent.Report::report)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("no incident report was emitted"));
        }
    }

    private static final class StubTriage implements TriagePort {

        private final String response;
        private final RuntimeException failure;

        StubTriage(String response) {
            this(response, null);
        }

        StubTriage(RuntimeException failure) {
            this(null, failure);
        }

        private StubTriage(String response, RuntimeException failure) {
            this.response = response;
            this.failure = failure;
        }

        @Override
        public String triage(String alert) {
            if (failure != null) {
                throw failure;
            }
            return response;
        }
    }

    private static final class StubSenior implements SeniorEngineerPort {

        private final String response;
        private String receivedTriageFindings = "";

        StubSenior() {
            this("ROOT CAUSE: escalated finding\nPATTERN: retry-storm");
        }

        StubSenior(String response) {
            this.response = response;
        }

        @Override
        public String deepDebug(String alert, String triageFindings) {
            this.receivedTriageFindings = triageFindings;
            return response;
        }
    }

    private static final class StubRemediation implements RemediationPort {

        @Override
        public String proposeOptions(String rootCause) {
            return """
                    [ROLLBACK]
                    Action: revert
                    ETA: 3

                    [HOTFIX]
                    Action: patch
                    ETA: 12
                    """;
        }

        @Override
        public String negotiate(String remediationOptions, String commsPushBack) {
            return "FIX POSITION: ROLLBACK";
        }
    }

    private static final class StubCommunication implements CommunicationPort {

        @Override
        public String pushBack(String remediationOptions) {
            return "COMMS POSITION: HOTFIX";
        }

        @Override
        public String statusPage(String rootCause, Decision decision) {
            return "TITLE: Degraded checkout\nSTATUS: identified";
        }
    }

    private record TestConfig() implements WarRoomConfig {

        @Override
        public String url() {
            return "http://localhost:8090";
        }

        @Override
        public Duration agentTimeout() {
            return Duration.ofSeconds(1);
        }

        @Override
        public int downtimeBudgetMinutes() {
            return 5;
        }

        @Override
        public Agents agents() {
            return new Agents() {

                @Override
                public String triage() {
                    return "http://localhost:8082";
                }

                @Override
                public String fix() {
                    return "http://localhost:8083";
                }

                @Override
                public String comms() {
                    return "http://localhost:8084";
                }

                @Override
                public String senior() {
                    return "http://localhost:8085";
                }
            };
        }
    }
}
