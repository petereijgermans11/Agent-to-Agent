package nl.petereijgermans.incident.fix;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

@QuarkusTest
class FixAgentCardTest {

    @Test
    void publishesItsAgentCardOnTheWellKnownPath() {
        given()
                .when().get("/.well-known/agent-card.json")
                .then()
                .statusCode(200)
                .body("name", equalTo("Fix Agent"))
                .body("url", equalTo("http://localhost:8080"))
                .body("preferredTransport", equalTo("JSONRPC"))
                .body("supportedInterfaces[0].url", equalTo("http://localhost:8080"))
                .body("version", equalTo("1.0.0"))
                .body("skills.id", contains("propose_fix", "propose_rollback"));
    }
}
