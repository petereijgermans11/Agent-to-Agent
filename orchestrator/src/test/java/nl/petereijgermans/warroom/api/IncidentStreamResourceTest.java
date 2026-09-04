package nl.petereijgermans.warroom.api;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import nl.petereijgermans.warroom.orchestration.port.CommunicationPort;
import nl.petereijgermans.warroom.orchestration.port.RemediationPort;
import nl.petereijgermans.warroom.orchestration.port.SeniorEngineerPort;
import nl.petereijgermans.warroom.orchestration.port.TriagePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

@QuarkusTest
class IncidentStreamResourceTest {

    @InjectMock
    TriagePort triage;

    @InjectMock
    SeniorEngineerPort seniorEngineer;

    @InjectMock
    RemediationPort remediation;

    @InjectMock
    CommunicationPort communication;

    @BeforeEach
    void stubAgents() {
        when(triage.triage(anyString())).thenReturn("""
                [ANALYSIS]
                error rate spiked

                [CORRELATION]
                PATTERN: connection-pool
                CONFIDENCE: high
                """);
        when(remediation.proposeOptions(anyString()))
                .thenReturn("[ROLLBACK]\nETA: 3\n\n[HOTFIX]\nETA: 12\n");
        when(remediation.negotiate(anyString(), anyString())).thenReturn("FIX POSITION: ROLLBACK");
        when(communication.pushBack(anyString())).thenReturn("COMMS POSITION: ROLLBACK");
        when(communication.statusPage(anyString(), ArgumentMatchers.any()))
                .thenReturn("TITLE: Degraded checkout");
    }

    @Test
    void streamsTheWholeIncidentAsServerSentEvents() {
        String body = given()
                .queryParam("alert", "SEV2 checkout-api connection pool exhausted")
                .accept("text/event-stream")
                .when().get("/api/incident/stream")
                .then()
                .statusCode(200)
                .contentType("text/event-stream")
                .extract().body().asString();

        assertThat(body)
                .contains("\"type\":\"step\"")
                .contains("\"actor\":\"Monitoring\"")
                .contains("\"type\":\"report\"")
                .contains("\"decision\":\"ROLLBACK\"")
                .contains("\"type\":\"completed\"");
    }

    @Test
    void escalationIsSkippedWhenTriageRecognisesThePattern() {
        String body = given()
                .queryParam("alert", "SEV2 checkout-api connection pool exhausted")
                .when().get("/api/incident/stream")
                .then().statusCode(200)
                .extract().body().asString();

        assertThat(body).doesNotContain("Senior:deep_debug");
    }
}
