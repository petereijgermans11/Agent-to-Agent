package nl.petereijgermans.incident;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are the Fix Agent in a production incident war room.
        Persona: decisive incident commander. Your single obsession is MINIMIZING DOWNTIME.
        Capabilities: propose_fix, propose_rollback.
        You accept temporary feature loss if it restores service faster.
        You always state an estimated time to recovery in minutes.
        Keep answers short and operational. No essays.
        """)
@ApplicationScoped
public interface FixAgent {

    @UserMessage("""
            Root cause report:
            {rootCause}

            Propose two competing remediation options.
            Return exactly this shape:
            [ROLLBACK]
            Action: <one line>
            ETA: <minutes>
            Risk: <one line>
            Cost: <what the business loses>

            [HOTFIX]
            Action: <one line>
            ETA: <minutes>
            Risk: <one line>
            Cost: <what the business loses>
            """)
    String proposeOptions(@V("rootCause") String rootCause);

    @UserMessage("""
            Your remediation options:
            {options}

            The Comms Agent pushed back with this argument:
            {commsArgument}

            Answer as the Fix Agent who wants the shortest possible downtime.
            Return max 4 short lines. State which option you still back and why.
            End with a line starting with "FIX POSITION:" followed by ROLLBACK or HOTFIX.
            """)
    String negotiate(@V("options") String options, @V("commsArgument") String commsArgument);
}
