package nl.petereijgermans.warroom.orchestration;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import nl.petereijgermans.warroom.config.WarRoomConfig;
import nl.petereijgermans.warroom.domain.Actor;

/// Maps every timeline [Actor] to the A2A endpoint it speaks from, so the UI can
/// show which service produced a step.
@ApplicationScoped
public class EndpointDirectory {

    private final Map<Actor, String> endpoints;

    public EndpointDirectory(WarRoomConfig config) {
        WarRoomConfig.Agents agents = config.agents();
        this.endpoints = Map.ofEntries(
                Map.entry(Actor.MONITORING, config.url()),
                Map.entry(Actor.TRIAGE_ANALYZE, agents.triage()),
                Map.entry(Actor.TRIAGE_CORRELATE, agents.triage()),
                Map.entry(Actor.TRIAGE_ESCALATE, agents.triage()),
                Map.entry(Actor.SENIOR_DEEP_DEBUG, agents.senior()),
                Map.entry(Actor.FIX_PROPOSE, agents.fix()),
                Map.entry(Actor.NEGOTIATION_COMMS, agents.comms()),
                Map.entry(Actor.NEGOTIATION_FIX, agents.fix()),
                Map.entry(Actor.NEGOTIATION_AGREED, config.url()),
                Map.entry(Actor.COMMS_STATUS_PAGE, agents.comms()),
                Map.entry(Actor.RESOLVED, config.url()));
    }

    public String endpointOf(Actor actor) {
        return endpoints.getOrDefault(actor, "");
    }
}
