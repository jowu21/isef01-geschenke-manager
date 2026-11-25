// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Randfälle der Eingabe für Anlässe und Einträge: Body ist kein JSON-Objekt, Zahlen außerhalb des Bereichs einer
 * Ganzzahl oder mit Nachkommastelle, leerer Filter {@code ?personId=}, Ändern eines vergangenen Geschenks nach dem
 * Löschen seines Anlasses.
 */
@IntegrationTest
@DisplayName("Einträge und Anlässe: Randfälle der Eingabe")
class InputEdgeCasesTest extends GiftApiTestBase {

    @ParameterizedTest(name = "Body {0}")
    @ValueSource(strings = {"[]", "\"x\"", "5"})
    @DisplayName(
            "Vertrag Problem MALFORMED_REQUEST: Body ist kein JSON-Objekt → 400 an POST /gifts und POST /occasions")
    void bodyIsNoObject(String body) {
        assertProblem(anna.post(GIFTS, body), 400, "MALFORMED_REQUEST");
        assertProblem(anna.post(OCCASIONS, body), 400, "MALFORMED_REQUEST");
        assertThat(listGifts(anna)).isEmpty();
        assertThat(customOccasions(anna)).isEmpty();
    }

    @ParameterizedTest(name = "reaction {0}")
    @ValueSource(strings = {"99999999999", "5.0", "4.5"})
    @DisplayName("Vertrag Problem MALFORMED: reaction außerhalb einer Ganzzahl oder mit Nachkommastelle → 400 MALFORMED"
            + " (nicht OUT_OF_RANGE)")
    void reactionNoInteger(String reaction) {
        String person = personWithoutBirthday(anna, "Max");
        String body = "{\"personId\": \"" + person + "\", \"title\": \"Tasse\", \"givenDate\": \"2026-11-01\","
                + " \"reaction\": " + reaction + "}";

        assertFieldError(anna.post(GIFTS, body), "reaction", "MALFORMED");
        assertThat(listGifts(anna)).isEmpty();
    }

    @Test
    @DisplayName("Vertrag listGifts personId (format uuid): leerer Wert → 400 MALFORMED, keine ungefilterte Liste")
    void emptyPersonFilter() {
        createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertFieldError(anna.get(GIFTS + "?personId="), "personId", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Gift occasionName: vergangenes Geschenk nach Löschen des Anlasses ändern (occasionId null)"
            + " → occasionName bleibt")
    void updateGivenAfterOccasionDeleted() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2025-12-18", "ONCE");
        JsonNode given =
                createGift(anna, GiftBody.create(person, "Tasse").occasionId(id).givenDate("2025-12-18"));
        assertThat(anna.put(
                                occasionPath(id),
                                OccasionBody.of("Julklapp", "2025-12-18", "ONCE")
                                        .toMap())
                        .status())
                .isEqualTo(200);
        assertThat(anna.delete(occasionPath(id)).status()).isEqualTo(204);

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(getGift(anna, id(given)))
                                .title("Große Tasse")
                                .toMap()),
                "ändern");

        assertThat(updated.path("title").asString()).isEqualTo("Große Tasse");
        assertNullField(updated, "occasionId");
        assertThat(updated.path("occasionName").asString()).isEqualTo("Julklapp");
    }
}
