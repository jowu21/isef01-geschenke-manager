// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Keine gültige UUID im Pfad → 404 {@code NOT_FOUND} (Regel Backend, wie bei Personen), auch bei ändernden Aufrufen
 * mit gültigem Body: Die Adresse zeigt auf nichts, ein Eingabefehler wäre irreführend.
 */
@IntegrationTest
@DisplayName("Einträge und Anlässe: keine UUID im Pfad")
class MalformedIdPathTest extends GiftApiTestBase {

    private static final String NO_UUID = "keine-uuid";

    @Test
    @DisplayName("Regel Backend: keine gültige UUID im Pfad → 404 NOT_FOUND, auch mit gültigem Body (PUT /gifts/{id})")
    void malformedIdIsNotFound() {
        assertProblem(anna.put(giftPath(NO_UUID), GiftBody.update("Buch").toMap()), 404, "NOT_FOUND");
    }
}
