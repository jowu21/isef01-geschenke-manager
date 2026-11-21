// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.LoggedInApiTestBase;
import geschenkemanager.testsupport.TestEndpoints;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Eine Anfrage, die sich als Ganzes nicht lesen lässt, ergibt 400
 * {@code MALFORMED_REQUEST} (Schema {@code Problem} in {@code openapi.yaml}: „Anfrage nicht lesbar“). Fehler in einzelnen
 * Feldern sind dagegen {@code VALIDATION_FAILED} (siehe {@link ValidationErrorTest}).
 */
@IntegrationTest
@DisplayName("Fehlerformat: Anfrage nicht lesbar (MALFORMED_REQUEST)")
class MalformedRequestTest extends LoggedInApiTestBase {

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: kein gültiges JSON → 400")
    void brokenJson() {
        assertProblem(
                api.raw("POST", TestEndpoints.ECHO, "application/json", "{\"name\": \"Anna\""),
                400,
                "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: leerer Body, obwohl der Endpunkt einen verlangt → 400")
    void missingBody() {
        assertProblem(api.raw("POST", TestEndpoints.ECHO, "application/json", null), 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: gültiges JSON, aber eine Liste statt eines Objekts → 400")
    void arrayInsteadOfObject() {
        assertProblem(api.raw("POST", TestEndpoints.ECHO, "application/json", "[]"), 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: falscher Content-Type (text/plain) → 400"
            + " (für 415 kennt der Vertrag nur UNSUPPORTED_IMAGE)")
    void wrongContentType() {
        assertProblem(
                api.raw("POST", TestEndpoints.ECHO, "text/plain", "{\"name\": \"Anna\"}"), 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: Body ganz ohne Content-Type → 400")
    void missingContentType() {
        assertProblem(api.raw("POST", TestEndpoints.ECHO, null, "{\"name\": \"Anna\"}"), 400, "MALFORMED_REQUEST");
    }
}
