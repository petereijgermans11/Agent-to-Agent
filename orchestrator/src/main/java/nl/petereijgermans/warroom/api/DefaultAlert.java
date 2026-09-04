package nl.petereijgermans.warroom.api;

import jakarta.enterprise.context.ApplicationScoped;

/// Alert payload used when the client opens the stream without one, for example
/// during a smoke test of the endpoint.
@ApplicationScoped
public class DefaultAlert {

    private static final String TEXT = """
            SEV2 alert fired at 03:14 UTC.
            service: checkout-api
            error_rate: 0.2% -> 46% within 90 seconds
            p99_latency: 180ms -> 9400ms
            recent log lines:
              WARN  HikariPool-1 - Connection is not available, request timed out after 30000ms
              ERROR checkout-api - could not obtain connection for order write
            last deploy: 11 minutes ago (release 2026.9.4)
            """;

    public String text() {
        return TEXT;
    }
}
