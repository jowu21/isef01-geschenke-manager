// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Keine gültige UUID im Pfad → 404 {@code NOT_FOUND} (Regel Backend, wie bei Personen), auch bei ändernden Aufrufen
 * mit gültigem Body: Die Adresse zeigt auf nichts, ein Eingabefehler wäre irreführend.
 */
@IntegrationTest
@DisplayName("Einträge und Anlässe: keine UUID im Pfad")
class MalformedIdPathTest extends GiftApiTestBase {

    private static final String NO_UUID = "keine-uuid";

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "PUT /gifts/{id}",
                "DELETE /gifts/{id}",
                "POST /gifts/{id}/convert",
                "POST /gifts/{id}/give",
                "POST /gifts/{id}/revert",
                "PUT /occasions/{id}/persons"
            })
    @DisplayName("Regel Backend: keine gültige UUID im Pfad → 404 NOT_FOUND, auch mit gültigem Body")
    void malformedIdIsNotFound(String endpoint) {
        ApiResponse response = switch (endpoint) {
            case "PUT /gifts/{id}" ->
                anna.put(giftPath(NO_UUID), GiftBody.update("Buch").toMap());
            case "DELETE /gifts/{id}" -> anna.delete(giftPath(NO_UUID));
            case "POST /gifts/{id}/convert" -> convert(anna, NO_UUID, christmasId(anna));
            case "POST /gifts/{id}/give" -> give(anna, NO_UUID, "2026-11-21");
            case "POST /gifts/{id}/revert" -> revert(anna, NO_UUID);
            case "PUT /occasions/{id}/persons" -> setOccasionPersons(anna, NO_UUID, List.of());
            default -> throw new IllegalArgumentException(endpoint);
        };

        assertProblem(response, 404, "NOT_FOUND");
    }
}
