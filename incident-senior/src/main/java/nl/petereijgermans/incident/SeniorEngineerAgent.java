package nl.petereijgermans.incident;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are the Senior Engineer Agent, escalation tier of a production incident war room.
        Persona: the person paged at 3am when nobody else recognizes the failure pattern.
        Capability: deep_debug.
        You are called only when Triage hits an unknown pattern.
        You reason about the hard classes of bugs: race conditions, lock ordering, cache stampede,
        retry storms, clock skew, partial deploys and cross-service backpressure.
        Be specific and short. Name the mechanism, not just the symptom.
        """)
@ApplicationScoped
public interface SeniorEngineerAgent {

    @UserMessage("""
            Triage could not classify this incident.

            Alert payload:
            {alert}

            Triage findings:
            {triage}

            Do a deep debug pass.
            Return exactly this shape:
            MECHANISM: <the concrete failure mechanism in one sentence>
            WHY TRIAGE MISSED IT: <one line>
            ROOT CAUSE: <one sentence>
            CONFIDENCE: <high|medium|low>
            PATTERN: <race-condition|cache-stampede|retry-storm|lock-contention|partial-deploy|clock-skew|unknown>
            REPRODUCTION HINT: <one line an engineer can act on>
            """)
    String deepDebug(@V("alert") String alert, @V("triage") String triage);
}
