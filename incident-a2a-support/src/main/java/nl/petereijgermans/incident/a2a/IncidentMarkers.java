package nl.petereijgermans.incident.a2a;

/// Section markers that form the lightweight wire protocol between the
/// orchestrator and the incident agents.
///
/// Both sides depend on these constants, so they live in the shared module
/// instead of being duplicated as string literals per module.
public final class IncidentMarkers {

    public static final String ANALYSIS = "[ANALYSIS]";
    public static final String CORRELATION = "[CORRELATION]";
    public static final String TRIAGE_FINDINGS = "[TRIAGE_FINDINGS]";
    public static final String COMMS_PUSHBACK = "[COMMS_PUSHBACK]";
    public static final String STATUS_PAGE = "[STATUS_PAGE]";
    public static final String DECISION = "[DECISION]";
    public static final String ROLLBACK = "[ROLLBACK]";
    public static final String HOTFIX = "[HOTFIX]";

    private IncidentMarkers() {
    }
}
