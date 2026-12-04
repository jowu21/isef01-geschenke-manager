// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.IDEA;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.SuggestionApiTestBase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Vorschläge übernehmen ({@code POST /persons/{id}/suggestions/accept}; E12.2; Regeln Backend): jeder Schlüssel aus
 * dem Katalog wird als Geschenkidee mit dem Titel des Katalogs angelegt (mit Aufgabe „Besorgen“, ENT-01), auch wenn er
 * gerade nicht vorgeschlagen wird. Unbekannter Schlüssel → 400. Ein Titel, den die Person schon hat (getrimmt, ohne
 * Groß-/Kleinschreibung, alle Status), wird übersprungen.
 *
 * <p>Nicht erneut geprüft (zentral): 401 ohne Anmeldung, 403 ohne CSRF-Token, keine UUID im Pfad.
 */
@IntegrationTest
@DisplayName("Vorschläge: übernehmen")
class AcceptSuggestionsTest extends SuggestionApiTestBase {

    // ---------------------------------------------------------------- Randfälle

    @Test
    @DisplayName("QZ-08, Regel Backend 404 vor 400: Person von bert oder unbekannt → 404, auch mit unbekanntem"
            + " Schlüssel; bei bert nichts angelegt")
    void unknownOrForeignPerson() {
        String berts = personWithoutBirthday(bert, "Bea");

        assertProblem(accept(anna, berts, List.of("kochen-kochkurs")), 404, "NOT_FOUND");
        assertProblem(accept(anna, berts, List.of("gibt-es-nicht")), 404, "NOT_FOUND");
        assertProblem(accept(anna, UUID.randomUUID().toString(), List.of("kochen-kochkurs")), 404, "NOT_FOUND");
        assertThat(listGifts(bert, berts)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            leere Liste            | {"keys": []}                                     | keys    | REQUIRED
            null                   | {"keys": null}                                   | keys    | REQUIRED
            zweiter unbekannt      | {"keys": ["kochen-kochkurs", "kochen-gibtsnicht"]} | keys[1] | UNKNOWN_REFERENCE
            Groß geschrieben       | {"keys": ["KOCHEN-KOCHKURS"]}                    | keys[0] | UNKNOWN_REFERENCE
            zweiter doppelt        | {"keys": ["kochen-kochkurs", "kochen-kochkurs"]} | keys[1] | DUPLICATE
            """)
    @DisplayName("Vertrag acceptSuggestions (minItems 1, uniqueItems), Regel Backend: keys leer oder null →"
            + " REQUIRED; unbekannter Schlüssel (genau wie im Katalog) → UNKNOWN_REFERENCE, doppelt → DUPLICATE, je mit"
            + " Index; nichts angelegt")
    void invalidKeys(String what, String body, String field, String code) {
        String max = personWithoutBirthday(anna, "Max");

        assertFieldError(anna.post(suggestionsPath(max) + "/accept", body), field, code);

        assertThat(listGifts(anna, max)).as("keine Idee angelegt").isEmpty();
    }

    // ---------------------------------------------------------------- Normalverhalten

    @Test
    @DisplayName("E12.2, ENT-01: zwei vorgeschlagene Schlüssel → 200 mit zwei neuen Ideen (Titel aus dem Katalog,"
            + " offene Aufgabe „Besorgen“, ohne Anlass); in GET /gifts sichtbar; danach nicht mehr vorgeschlagen")
    void createsIdeas() {
        String max = personWith(anna, "Max", c("Kochen", IDEA));
        assertThat(suggestionKeys(anna, max)).contains("kochen-kochkurs", "kochen-backbuch");

        List<JsonNode> created = acceptOk(anna, max, List.of("kochen-kochkurs", "kochen-backbuch"));

        assertThat(titles(created)).containsExactlyInAnyOrder("Kochkurs", "Backbuch");
        for (JsonNode idea : created) {
            assertThat(idea.path("personId").asString()).isEqualTo(max);
            assertThat(idea.path("status").asString()).isEqualTo("IDEA");
            assertThat(taskTexts(idea)).containsExactly(DEFAULT_TASK);
            assertThat(taskDone(idea)).containsExactly(false);
            assertNullField(idea, "occasionId");
            assertNullField(idea, "givenDate");
        }
        assertThat(titles(listGifts(anna, max)))
                .containsExactlyInAnyOrder(TITLE_FOR_THEME.get("Kochen"), "Kochkurs", "Backbuch");
        assertThat(suggestionKeys(anna, max)).doesNotContain("kochen-kochkurs", "kochen-backbuch");
    }

    @Test
    @DisplayName("E12.9, Regel Backend: Titel schon vorhanden (andere Schreibweise, auch als vergangenes Geschenk mit"
            + " Reaktion 1) → übersprungen, nur der neue angelegt; dasselbe noch einmal → 200 mit leerer Liste;"
            + " derselbe Titel bei einer anderen Person zählt nicht")
    void skipsExistingTitles() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "kochkurs");
        createGift(
                anna, GiftBody.create(max, "GEWÜRZSET").givenDate("2026-11-01").reaction(1));
        String eva = personWithoutBirthday(anna, "Eva");
        createIdea(anna, eva, "Backbuch");

        List<JsonNode> created =
                acceptOk(anna, max, List.of("kochen-kochkurs", "kochen-gewuerzset", "kochen-backbuch"));

        assertThat(titles(created)).containsExactly("Backbuch");
        assertThat(titles(listGifts(anna, max))).containsExactlyInAnyOrder("kochkurs", "GEWÜRZSET", "Backbuch");
        assertThat(acceptOk(anna, max, List.of("kochen-backbuch"))).isEmpty();
        assertThat(listGifts(anna, max)).hasSize(3);
    }

    @Test
    @DisplayName("Regel Backend: jeder Schlüssel aus dem Katalog geht, auch ohne Vorschlag (Person ohne Einträge und"
            + " Tags) → 200 mit der Idee „Powerbank“")
    void acceptsAnyCatalogKey() {
        String max = personWithoutBirthday(anna, "Max");
        assertThat(suggestions(anna, max)).isEmpty();

        List<JsonNode> created = acceptOk(anna, max, List.of("technik-powerbank"));

        assertThat(titles(created)).containsExactly("Powerbank");
        assertThat(titles(listGifts(anna, max))).containsExactly("Powerbank");
    }
}
