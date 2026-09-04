package nl.petereijgermans.incident.triage;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

@QuarkusTest
class TriageAgentCardTest {

    @Test
    void publishesItsAgentCardOnTheWellKnownPath() {
        given()
                .when().get("/.well-known/agent-card.json")
                .then()
                .statusCode(200)
                .body("name", equalTo("Triage Agent"))
                .body("protocolVersion", equalTo("0.3.0"))
                .body("url", equalTo("http://localhost:8080"))
                .body("version", equalTo("1.0.0"))
                .body("skills.id", contains("analyze_logs", "correlate"));
    }
}
