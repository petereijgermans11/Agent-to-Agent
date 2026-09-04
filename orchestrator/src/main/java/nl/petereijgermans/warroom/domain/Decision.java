package nl.petereijgermans.warroom.domain;

import java.util.Objects;

/// The remediation the war room settled on, plus the reasoning that produced it.
public record Decision(RemediationChoice choice, String reason) {

    public Decision {
        Objects.requireNonNull(choice, "choice");
        Objects.requireNonNull(reason, "reason");
    }
}
