package nl.petereijgermans.warroom.config;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.time.Duration;

/// All tunable knobs of the war room, externalised from the code.
@ConfigMapping(prefix = "warroom")
public interface WarRoomConfig {

    /// Base URL of the orchestrator itself, used as the endpoint for its own steps.
    String url();

    /// How long a single remote agent call may take before it is treated as failed.
    @WithDefault("45s")
    Duration agentTimeout();

    /// Maximum acceptable downtime; a hotfix ETA above this budget forces a rollback.
    @WithDefault("5")
    int downtimeBudgetMinutes();

    Agents agents();

    /// A2A endpoints of the remote incident agents.
    interface Agents {

        String triage();

        String fix();

        String comms();

        String senior();
    }
}
