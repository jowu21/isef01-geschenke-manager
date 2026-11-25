// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Einträge: {@code POST /gifts/{id}/convert} (E9.1: Idee → Geschenk, indem der Anlass festgelegt wird; Aufgaben
 * bleiben). Nur aus {@code IDEA}, sonst 409 {@code INVALID_TRANSITION}; Geburtstag ohne Geburtsdatum → 409
 * {@code NO_BIRTHDAY}; vorbeigegangener einmaliger Anlass → 409 {@code OCCASION_IN_PAST}.
 */
@IntegrationTest
@DisplayName("Einträge: Idee umwandeln")
class ConvertGiftTest extends GiftApiTestBase {

    @Test
    @DisplayName("E9.1, E4.2: Idee mit eigenen Aufgaben → IN_PROGRESS mit dem neuen Anlass (ersetzt „geplant für“);"
            + " Aufgaben bleiben mit IDs und Reihenfolge, offen")
    void convertKeepsTasks() {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode idea = createIdea(anna, person, "Buch", christmasId(anna));
        idea = ok(addTask(anna, id(idea), "Einpacken"), "Aufgabe");
        String yearly = createOccasion(anna, "Namenstag", "2000-03-19", "YEARLY");

        JsonNode gift = ok(convert(anna, id(idea), yearly), "umwandeln");

        assertThat(gift.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(gift.path("occasionId").asString()).isEqualTo(yearly);
        assertThat(gift.path("occasionName").asString()).isEqualTo("Namenstag");
        assertThat(gift.path("plannedDate").asString()).isEqualTo("2027-03-19");
        assertThat(gift.path("tasks")).isEqualTo(idea.path("tasks"));
        assertThat(id(gift)).isEqualTo(id(idea));
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
        assertGiftSchema(gift);
    }

    @Test
    @DisplayName("Regel Backend: Person muss dem Anlass nicht zugewiesen sein – Geburtstag mit Geburtsdatum genügt")
    void convertForBirthdayWithoutAssignment() {
        String person = personWithBirthday(anna, "Max", 3, 4, null);
        JsonNode idea = createIdea(anna, person, "Buch");

        JsonNode gift = ok(convert(anna, id(idea), birthdayId(anna)), "umwandeln");

        assertThat(gift.path("plannedDate").asString()).isEqualTo("2027-04-03");
    }

    @ParameterizedTest(name = "aus {0}")
    @ValueSource(strings = {"IN_PROGRESS", "READY", "GIVEN"})
    @DisplayName("Vertrag convertGift INVALID_TRANSITION: nur aus IDEA – sonst 409, unverändert")
    void onlyFromIdea(String status) {
        JsonNode gift = giftInStatus(anna, status);
        String occasion = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");

        assertProblem(convert(anna, id(gift), occasion), 409, "INVALID_TRANSITION");
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("Vertrag convertGift NO_BIRTHDAY: Geburtstag bei Person ohne Geburtstag → 409, bleibt Idee")
    void birthdayWithoutBirthday() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertProblem(convert(anna, id(idea), birthdayId(anna)), 409, "NO_BIRTHDAY");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
    }

    @Test
    @DisplayName("Vertrag convertGift OCCASION_IN_PAST: einmaliger Anlass gestern → 409; heute → 200 (Grenzwert)")
    void onceYesterdayAndToday() {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode idea = createIdea(anna, person, "Buch");
        String yesterday = createOccasion(anna, "Gestern", "2026-11-20", "ONCE");
        String today = createOccasion(anna, "Heute", "2026-11-21", "ONCE");

        assertProblem(convert(anna, id(idea), yesterday), 409, "OCCASION_IN_PAST");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
        assertThat(ok(convert(anna, id(idea), today), "umwandeln")
                        .path("plannedDate")
                        .asString())
                .isEqualTo("2026-11-21");
    }

    @Test
    @DisplayName("QZ-17: 21.11. 23:30 UTC ist in Wien schon der 22.11. → einmaliger Anlass am 21.11. vorbei (409)")
    void onceInPastViennaNotUtc() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        String once = createOccasion(anna, "Samstag", "2026-11-21", "ONCE");
        clock.setInstant(Instant.parse("2026-11-21T23:30:00Z"));

        assertProblem(convert(anna, id(idea), once), 409, "OCCASION_IN_PAST");
    }

    @ParameterizedTest(name = "Body {0}")
    @ValueSource(strings = {"{}", "{\"occasionId\": null}"})
    @DisplayName("Vertrag ConvertRequest (occasionId Pflicht): fehlt oder null → 400 REQUIRED")
    void occasionIdRequired(String body) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));

        assertFieldError(anna.post(giftPath(id(idea)) + "/convert", body), "occasionId", "REQUIRED");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
    }

    @Test
    @DisplayName("QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Anlass unbekannt oder von bert → 400 an occasionId")
    void unknownOccasion() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertFieldError(convert(anna, id(idea), UUID.randomUUID().toString()), "occasionId", "UNKNOWN_REFERENCE");
        assertFieldError(convert(anna, id(idea), christmasId(bert)), "occasionId", "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: vergangenes Geschenk ohne occasionId → 400 vor 409; mit"
            + " vorbeigegangenem Anlass → INVALID_TRANSITION vor OCCASION_IN_PAST")
    void checkOrder() {
        JsonNode given = giftInStatus(anna, "GIVEN");
        String past = createOccasion(anna, "Gestern", "2026-11-20", "ONCE");

        assertFieldError(convert(anna, id(given), null), "occasionId", "REQUIRED");
        assertProblem(convert(anna, id(given), past), 409, "INVALID_TRANSITION");
    }

    @Test
    @DisplayName("QZ-08, Vertrag convertGift NOT_FOUND: Eintrag eines anderen Kontos → 404, auch ohne occasionId"
            + " (404 vor 400); unbekannte ID → 404")
    void notFound() {
        JsonNode bertsIdea = createIdea(bert, personWithoutBirthday(bert, "Berts Max"), "Buch");

        assertProblem(convert(anna, id(bertsIdea), null), 404, "NOT_FOUND");
        assertProblem(convert(anna, id(bertsIdea), christmasId(anna)), 404, "NOT_FOUND");
        assertProblem(convert(anna, UUID.randomUUID().toString(), christmasId(anna)), 404, "NOT_FOUND");
        assertThat(getGift(bert, id(bertsIdea))).isEqualTo(bertsIdea);
    }
}
