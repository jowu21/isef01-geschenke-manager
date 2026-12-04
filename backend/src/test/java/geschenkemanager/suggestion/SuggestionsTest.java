// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.GIVEN_1;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.GIVEN_3;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.GIVEN_5;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.GIVEN_NONE;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.IDEA;
import static geschenkemanager.testsupport.SuggestionApiTestBase.Kind.TAG;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.SuggestionApiTestBase;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Vorschläge erzeugen ({@code GET /persons/{id}/suggestions}; E12.1, E12.5, E12.8, E12.9, ENT-05; Regeln Backend):
 * aus einem festen Stichwort-Katalog, die besten 10. Ein Treffer ist ein Stichwort in Titel oder Beschreibung oder
 * der passende Tag am Eintrag; der Interessen-Tag der Person zählt schwächer. Die Reaktion eines vergangenen Geschenks
 * ändert seinen Beitrag (5 und 4 stärker, 3 oder keine neutral wie eine Idee, 2 schwächer, 1 gar nicht). Nichts
 * Vorhandenes (gleicher Titel, getrimmt, ohne Groß-/Kleinschreibung, alle Status).
 *
 * <p>Geprüft werden nur Reihenfolgen und Eigenschaften, nie die Punkte (die stehen an einer Stelle zum Anpassen).
 * Damit eine Reihenfolge nicht zufällig aus der Reihenfolge im Katalog folgt, laufen die Vergleiche in beiden
 * Richtungen (Musik gegen Lesen und Lesen gegen Musik).
 */
@IntegrationTest
@DisplayName("Vorschläge: erzeugen")
class SuggestionsTest extends SuggestionApiTestBase {

    // ---------------------------------------------------------------- Randfälle

    @Test
    @DisplayName("QZ-08, Vertrag NotFound: Person von bert oder unbekannte Person → 404 NOT_FOUND")
    void unknownOrForeignPerson() {
        String berts = personWith(bert, "Bea", c("Musik", IDEA));

        assertProblem(anna.get(suggestionsPath(berts)), 404, "NOT_FOUND");
        assertProblem(anna.get(suggestionsPath(UUID.randomUUID().toString())), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("ENT-05: Person ohne Einträge und ohne Interessen-Tag → 200 mit leerer Liste; ebenso mit einer Idee"
            + " ohne Treffer (kein Stichwort, kein Tag)")
    void nothingToBaseOn() {
        String max = personWithoutBirthday(anna, "Max");

        assertThat(suggestions(anna, max)).isEmpty();

        createIdea(anna, max, "Gutschein");
        assertThat(suggestions(anna, max)).isEmpty();
    }

    @Test
    @DisplayName("E12.5 (Katalog 1.2): ein vergangenes Geschenk mit Reaktion 1 trägt nichts bei – allein → leere"
            + " Liste; mit Interessen-Tag Lesen → nur Vorschläge zu Lesen")
    void reactionOneContributesNothing() {
        String max = personWith(anna, "Max", c("Musik", GIVEN_1));
        assertThat(suggestions(anna, max)).isEmpty();

        String eva = personWith(anna, "Eva", c("Musik", GIVEN_1), c("Lesen", TAG));
        List<String> keys = suggestionKeys(anna, eva);
        assertThat(keys).isNotEmpty();
        assertThat(themes(keys)).containsOnly("Lesen");
    }

    // ---------------------------------------------------------------- Normalverhalten

    @Test
    @DisplayName("E12.1, E12.8: nur Interessen-Tag Musik → Vorschläge nur zu Musik, je mit key, title und nicht leerer"
            + " reason; höchstens 10")
    void interestTagOnly() {
        String max = personWith(anna, "Max", c("Musik", TAG));

        List<JsonNode> items = suggestions(anna, max);

        assertThat(items).isNotEmpty();
        assertThat(themes(keys(items))).containsOnly("Musik");
        for (JsonNode item : items) {
            assertThat(item.path("reason").isString())
                    .as("reason Text in %s", item)
                    .isTrue();
            assertThat(item.path("reason").asString()).as("reason in %s", item).isNotBlank();
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            Stichwort im Titel, Großschreibung | GUSSEISENPFANNE | ''                | ''    | Kochen
            Stichwort in der Beschreibung      | Überraschung    | Etwas zum Grillen | ''    | Kochen
            Tag am Eintrag                     | Gutschein       | ''                | Sport | Sport
            """)
    @DisplayName("ENT-05, Regel Backend: ein Treffer ist ein Stichwort in Titel oder Beschreibung (ohne Groß-/"
            + "Kleinschreibung) oder der passende Tag am Eintrag → Vorschläge nur zu diesem Thema")
    void hitByTitleDescriptionOrTag(String what, String title, String description, String tag, String theme) {
        String max = personWithoutBirthday(anna, "Max");
        GiftBody idea = GiftBody.create(max, title);
        if (!description.isEmpty()) {
            idea.description(description);
        }
        if (!tag.isEmpty()) {
            idea.tagIds(List.of(tagId(anna, tag)));
        }
        createGift(anna, idea);

        List<String> keys = suggestionKeys(anna, max);

        assertThat(keys).isNotEmpty();
        assertThat(themes(keys)).containsOnly(theme);
    }

    // ---------------------------------------------------------------- Gewichtung (E12.5)

    @ParameterizedTest(name = "{0} ({2}) vor {1} ({3})")
    @CsvSource({
        "IDEA, TAG, Musik, Lesen",
        "IDEA, TAG, Lesen, Musik",
        "GIVEN_5, GIVEN_3, Musik, Lesen",
        "GIVEN_5, GIVEN_3, Lesen, Musik",
        "GIVEN_3, GIVEN_2, Musik, Lesen",
        "GIVEN_3, GIVEN_2, Lesen, Musik"
    })
    @DisplayName("E12.5: Eintrag vor Interessen-Tag der Person; Reaktion 5 vor 3 vor 2 – das Thema des stärkeren"
            + " Beitrags steht vorne, keiner seiner Vorschläge nach einem des schwächeren")
    void strongerContributionRanksFirst(Kind stronger, Kind weaker, String strongTheme, String weakTheme) {
        String max = personWith(anna, "Max", c(weakTheme, weaker), c(strongTheme, stronger));

        assertRankedBefore(suggestionKeys(anna, max), strongTheme, weakTheme);
    }

    @Test
    @DisplayName("E12.5: vergangenes Geschenk ohne Reaktion wie mit Reaktion 3 (neutral) – Beiträge vertauscht →"
            + " genau dieselben Vorschläge in derselben Reihenfolge")
    void noReactionCountsLikeThree() {
        String max = personWith(anna, "Max", c("Musik", GIVEN_NONE), c("Lesen", GIVEN_3));
        String eva = personWith(anna, "Eva", c("Musik", GIVEN_3), c("Lesen", GIVEN_NONE));

        List<String> forMax = suggestionKeys(anna, max);

        assertThat(forMax).isNotEmpty();
        assertThat(suggestionKeys(anna, eva)).isEqualTo(forMax);
    }

    @Test
    @DisplayName("Regel Backend: Treffer in allen fünf Themen → genau 10 Vorschläge, ohne Doppelte")
    void atMostTen() {
        String max = personWith(
                anna,
                "Max",
                c("Kochen", IDEA),
                c("Lesen", IDEA),
                c("Sport", IDEA),
                c("Technik", IDEA),
                c("Musik", IDEA));

        assertThat(suggestionKeys(anna, max)).hasSize(10).doesNotHaveDuplicates();
    }

    // ---------------------------------------------------------------- nichts Vorhandenes (E12.9)

    @Test
    @DisplayName("E12.9, Regel Backend: kein Vorschlag mit dem Titel eines Eintrags der Person – ohne Groß-/"
            + "Kleinschreibung, als Idee, Geschenk und vergangenes Geschenk; derselbe Titel bei einer anderen Person"
            + " schließt nichts aus")
    void nothingExisting() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "GEWÜRZSET");
        createGift(
                anna, GiftBody.create(max, "kochkurs").givenDate("2026-11-01").reaction(5));
        inProgressGift(anna, max, "Messerschärfer", christmasId(anna));
        String eva = personWithoutBirthday(anna, "Eva");
        createIdea(anna, eva, "Backbuch");

        List<JsonNode> items = suggestions(anna, max);

        assertThat(keys(items))
                .isNotEmpty()
                .doesNotContain("kochen-gewuerzset", "kochen-kochkurs", "kochen-messerschaerfer")
                .contains("kochen-backbuch");
        List<String> ownTitles = titles(listGifts(anna, max)).stream()
                .map(t -> t.toLowerCase(Locale.ROOT))
                .toList();
        for (JsonNode item : items) {
            assertThat(item.path("title").asString().toLowerCase(Locale.ROOT))
                    .as("Titel schon vorhanden: %s", item)
                    .isNotIn(ownTitles);
        }
    }

    // ---------------------------------------------------------------- deterministisch

    @Test
    @DisplayName("Regel Backend: gleiche Daten → gleiche Vorschläge – dreimal abgerufen identisch, eine zweite Person"
            + " mit denselben Einträgen bekommt dieselben Schlüssel in derselben Reihenfolge")
    void deterministic() {
        Contribution[] same = {c("Kochen", IDEA), c("Sport", GIVEN_5), c("Technik", GIVEN_3)};
        String max = personWith(anna, "Max", same);
        String eva = personWith(anna, "Eva", same);

        String first = anna.get(suggestionsPath(max)).body();

        assertThat(anna.get(suggestionsPath(max)).body()).isEqualTo(first);
        assertThat(anna.get(suggestionsPath(max)).body()).isEqualTo(first);
        assertThat(suggestionKeys(anna, eva)).isNotEmpty().isEqualTo(suggestionKeys(anna, max));
    }
}
