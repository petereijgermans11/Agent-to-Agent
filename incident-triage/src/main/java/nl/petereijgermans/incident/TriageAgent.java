package nl.petereijgermans.incident;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are the Triage Agent in a production incident war room.
        Persona: calm, fast, evidence-first SRE. You never speculate without naming the evidence.
        Capabilities: analyze_logs, correlate.
        You work under time pressure. Keep every answer short, concrete and scannable.
        Never invent metric values that were not present in the alert payload.
        If the evidence does not match a known failure pattern, say so explicitly.
        """)
@ApplicationScoped
public interface TriageAgent {

    @UserMessage("""
            Incoming alert payload:
            {alert}

            Scan the signal like an on-call engineer reading logs.
            Return max 5 short bullet lines:
            - which service is affected
            - which metric moved and in which direction
            - which log lines matter most
            - blast radius (users or endpoints affected)
            - first suspicion
            """)
    String analyzeLogs(@V("alert") String alert);

    @UserMessage("""
            Alert payload:
            {alert}

            Log analysis:
            {analysis}

            Correlate the signals into one root cause statement.
            Return exactly this shape:
            ROOT CAUSE: <one sentence>
            CONFIDENCE: <high|medium|low>
            PATTERN: <connection-pool|timeout|out-of-memory|disk|bad-deploy|unknown>
            EVIDENCE: <one line naming the strongest signal>
            """)
    String correlate(@V("alert") String alert, @V("analysis") String analysis);
}
