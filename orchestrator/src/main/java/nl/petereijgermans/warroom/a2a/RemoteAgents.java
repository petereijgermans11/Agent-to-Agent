package nl.petereijgermans.warroom.a2a;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.V;

/// Typed views on the remote A2A agents, used by [A2aAgentClients] to build
/// LangChain4j A2A proxies.
///
/// Every incident agent exposes a single text-in/text-out skill, so one method per
/// interface is enough; the concrete skill is selected by the markers in the
/// payload.
public final class RemoteAgents {

    private RemoteAgents() {
    }

    public interface Triage {

        @Agent
        String triageIncident(@V("alert") String alert);
    }

    public interface SeniorEngineer {

        @Agent
        String deepDebug(@V("alert") String alert);
    }

    public interface Fix {

        @Agent
        String proposeRemediation(@V("rootCause") String rootCause);
    }

    public interface Comms {

        @Agent
        String notifyStakeholders(@V("options") String options);
    }
}
