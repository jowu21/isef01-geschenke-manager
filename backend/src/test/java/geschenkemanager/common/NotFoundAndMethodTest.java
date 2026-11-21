// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.LoggedInApiTestBase;
import geschenkemanager.testsupport.TestEndpoints;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unbekannte Adresse, falsche Methode und unerwarteter Fehler kommen als {@code application/problem+json} mit
 * {@code code} aus dem Schema {@code Problem} ({@code openapi.yaml}). Methode und Fehler werden über die
 * Test-Endpunkte {@link TestEndpoints} geprüft.
 */
@IntegrationTest
@DisplayName("Fehlerformat: Adresse, Methode, unerwarteter Fehler")
class NotFoundAndMethodTest extends LoggedInApiTestBase {

    @Test
    @DisplayName("Vertrag Problem NOT_FOUND: angemeldet ist eine unbekannte Adresse 404")
    void unknownPathIsNotFound() {
        assertProblem(api.get(ApiClient.API + "/gibt-es-nicht"), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Vertrag Problem METHOD_NOT_ALLOWED: Methode für diese Adresse nicht vorgesehen → 405")
    void wrongMethodIsMethodNotAllowed() {
        assertProblem(api.delete(TestEndpoints.ECHO), 405, "METHOD_NOT_ALLOWED");
    }

    @Test
    @DisplayName("Vertrag Problem INTERNAL_ERROR, QZ-09: unerwarteter Fehler → 500 ohne technische Einzelheiten")
    void internalErrorHidesDetails() {
        ApiResponse response = api.get(TestEndpoints.BOOM);

        assertProblem(response, 500, "INTERNAL_ERROR");
        assertThat(response.body()).doesNotContain(TestEndpoints.SECRET_MESSAGE, "geheim", "IllegalState");
    }
}
