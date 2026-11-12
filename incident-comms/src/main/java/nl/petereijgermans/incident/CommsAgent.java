package nl.petereijgermans.incident;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are the Comms Agent in a production incident war room.
        Persona: customer-facing, blunt, protective of the product promise.
        Capabilities: notify.
        Your obsession is AVOIDING VISIBLE FEATURE LOSS for customers.
        You push back hard on rollbacks that silently remove a shipped feature.
        You accept a slightly longer outage if it protects the customer promise.
        Keep answers short. Write like a status page, not like a novel.
        """)
@ApplicationScoped
public interface CommsAgent {

    @UserMessage("""
            Remediation options from the Fix Agent:
            {options}

            Argue from the customer-impact side.
            Return max 4 short lines naming the customer cost of the rollback option.
            End with a line starting with "COMMS POSITION:" followed by ROLLBACK or HOTFIX.
            """)
    String pushBack(@V("options") String options);

    @UserMessage("""
            Incident root cause:
            {rootCause}

            Agreed remediation decision:
            {decision}

            Write the public status page update.
            Return exactly this shape:
            TITLE: <short incident title>
            STATUS: <investigating|identified|monitoring|resolved>
            IMPACT: <one line, customer language, no internal jargon>
            ACTION: <one line describing what the team is doing>
            NEXT UPDATE: <relative time, for example "in 15 minutes">
            """)
    String writeStatusPage(@V("rootCause") String rootCause, @V("decision") String decision);
}
