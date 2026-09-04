package nl.petereijgermans.warroom.policy;

import static org.assertj.core.api.Assertions.assertThat;

import nl.petereijgermans.warroom.domain.Decision;
import nl.petereijgermans.warroom.domain.RemediationChoice;
import org.junit.jupiter.api.Test;

class DecisionPolicyTest {

    private static final String OPTIONS = """
            [ROLLBACK]
            Action: revert the release
            ETA: 3

            [HOTFIX]
            Action: raise the pool ceiling
            ETA: 12
            """;

    private final DecisionPolicy policy = new DecisionPolicy(5);

    @Test
    void followsBothAgentsWhenTheyConverge() {
        Decision decision = policy.decide(OPTIONS, "COMMS POSITION: HOTFIX", "FIX POSITION: HOTFIX");

        assertThat(decision.choice()).isEqualTo(RemediationChoice.HOTFIX);
        assertThat(decision.reason()).contains("converged");
    }

    @Test
    void picksRollbackWhenTheHotfixEtaExceedsTheDowntimeBudget() {
        Decision decision = policy.decide(OPTIONS, "COMMS POSITION: HOTFIX", "FIX POSITION: ROLLBACK");

        assertThat(decision.choice()).isEqualTo(RemediationChoice.ROLLBACK);
        assertThat(decision.reason()).contains("12 min").contains("5 min");
    }

    @Test
    void picksHotfixWhenItFitsInsideTheDowntimeBudget() {
        String fastHotfix = OPTIONS.replace("ETA: 12", "ETA: 4");

        Decision decision = policy.decide(fastHotfix, "COMMS POSITION: HOTFIX", "FIX POSITION: ROLLBACK");

        assertThat(decision.choice()).isEqualTo(RemediationChoice.HOTFIX);
    }

    @Test
    void fallsBackToRollbackWhenNoHotfixEtaWasPublished() {
        Decision decision = policy.decide("[ROLLBACK]\nETA: 3", "no position", "no position");

        assertThat(decision.choice()).isEqualTo(RemediationChoice.ROLLBACK);
        assertThat(decision.reason()).contains("no hotfix ETA");
    }

    @Test
    void readsThePositionThatIsNamedFirstAfterTheLabel() {
        Decision decision = policy.decide(OPTIONS,
                "Rollback hurts customers.\nCOMMS POSITION: HOTFIX not ROLLBACK",
                "Downtime hurts more.\nFIX POSITION: HOTFIX over ROLLBACK");

        assertThat(decision.choice()).isEqualTo(RemediationChoice.HOTFIX);
    }
}
