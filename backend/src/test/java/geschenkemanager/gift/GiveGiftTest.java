// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Einträge: {@code POST /gifts/{id}/give} (E2.2 verschenken, auch direkt aus einer Idee; E12.4 Reaktion). Aus
 * {@code GIVEN} → 409 {@code INVALID_TRANSITION}; {@code givenDate} Pflicht, höchstens heute (Europe/Vienna). Anlass
 * bei einer Idee aus dem Request, sonst ihr „geplant für“; bei {@code IN_PROGRESS}/{@code READY} bleibt der Anlass.
 */
@IntegrationTest
@DisplayName("Einträge: verschenken")
class GiveGiftTest extends GiftApiTestBase {

    @ParameterizedTest(name = "aus {0}")
    @ValueSource(strings = {"IDEA", "IN_PROGRESS", "READY"})
    @DisplayName("E2.2: aus IDEA, IN_PROGRESS und READY → GIVEN mit givenDate heute und Reaktion; plannedDate null")
    void giveFromEveryOpenStatus(String status) {
        JsonNode gift = giftInStatus(anna, status);

        JsonNode given = ok(give(anna, id(gift), giveBody("2026-11-21", 4, null)), "verschenken");

        assertThat(given.path("status").asString()).isEqualTo("GIVEN");
        assertThat(given.path("givenDate").asString()).isEqualTo("2026-11-21");
        assertThat(given.path("reaction").asInt()).isEqualTo(4);
        assertNullField(given, "plannedDate");
        assertThat(given.path("tasks")).as("Aufgaben bleiben").isEqualTo(gift.path("tasks"));
        assertThat(getGift(anna, id(gift))).isEqualTo(given);
        assertGiftSchema(given);
    }

    @Test
    @DisplayName("Vertrag giveGift: Idee ohne occasionId im Request behält ihr „geplant für“ als Anlass")
    void ideaKeepsPlannedFor() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));

        JsonNode given = ok(give(anna, id(idea), "2026-11-21"), "verschenken");

        assertThat(given.path("occasionId").asString()).isEqualTo(christmasId(anna));
        assertThat(given.path("occasionName").asString()).isEqualTo("Weihnachten");
    }

    @Test
    @DisplayName("Vertrag giveGift: Idee mit occasionId im Request → dieser Anlass ersetzt „geplant für“, auch ein"
            + " vorbeigegangener einmaliger")
    void ideaTakesOccasionFromRequest() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        String past = createOccasion(anna, "Feier", "2026-11-14", "ONCE");

        JsonNode given = ok(give(anna, id(idea), giveBody("2026-11-14", null, past)), "verschenken");

        assertThat(given.path("occasionId").asString()).isEqualTo(past);
        assertThat(given.path("occasionName").asString()).isEqualTo("Feier");
        assertNullField(given, "reaction");
    }

    @Test
    @DisplayName("Vertrag giveGift: Idee ohne „geplant für“ und ohne occasionId → vergangenes Geschenk ohne Anlass")
    void ideaWithoutOccasion() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode given = ok(give(anna, id(idea), "2026-11-21"), "verschenken");

        assertNullField(given, "occasionId");
        assertNullField(given, "occasionName");
    }

    @Test
    @DisplayName("Vertrag giveGift: bei IN_PROGRESS wird occasionId im Request ignoriert, der Anlass bleibt")
    void giftIgnoresOccasionFromRequest() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        String other = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");

        JsonNode given = ok(give(anna, id(gift), giveBody("2026-11-21", null, other)), "verschenken");

        assertThat(given.path("occasionId").asString()).isEqualTo(christmasId(anna));
    }

    @ParameterizedTest(name = "aus {0}")
    @ValueSource(strings = {"IN_PROGRESS", "READY"})
    @DisplayName("Regel Backend: bei IN_PROGRESS/READY wird auch eine unbekannte occasionId (gültige UUID) ignoriert"
            + " → 200, Anlass bleibt")
    void giftIgnoresUnknownOccasion(String status) {
        JsonNode gift = giftInStatus(anna, status);

        JsonNode given = ok(
                give(
                        anna,
                        id(gift),
                        giveBody("2026-11-21", null, UUID.randomUUID().toString())),
                "verschenken");

        assertThat(given.path("status").asString()).isEqualTo("GIVEN");
        assertThat(given.path("occasionId").asString()).isEqualTo(christmasId(anna));
    }

    @Test
    @DisplayName("Regel Backend: Idee mit Anlass Geburtstag verschenken, Person ohne Geburtsdatum → 200, kein"
            + " NO_BIRTHDAY")
    void ideaToBirthdayWithoutBirthday() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode given = ok(give(anna, id(idea), giveBody("2026-11-21", null, birthdayId(anna))), "verschenken");

        assertThat(given.path("occasionId").asString()).isEqualTo(birthdayId(anna));
        assertThat(given.path("occasionName").asString()).isEqualTo("Geburtstag");
    }

    @Test
    @DisplayName("Vertrag giveGift: Geschenk, dessen einmaliger Anlass inzwischen vorbei ist, lässt sich verschenken")
    void giftWithOnceOccasionInPast() {
        String once = createOccasion(anna, "Feier", "2026-11-28", "ONCE");
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", once);
        clock.setToday(LocalDate.of(2026, 11, 30));

        JsonNode given = ok(give(anna, id(gift), "2026-11-28"), "verschenken");

        assertThat(given.path("occasionName").asString()).isEqualTo("Feier");
    }

    @Test
    @DisplayName("Vertrag giveGift INVALID_TRANSITION: aus GIVEN → 409, unverändert (kein zweites Verschenken)")
    void notFromGiven() {
        JsonNode given = giftInStatus(anna, "GIVEN");

        assertProblem(give(anna, id(given), giveBody("2026-11-21", 5, null)), 409, "INVALID_TRANSITION");
        assertThat(getGift(anna, id(given))).isEqualTo(given);
    }

    @Test
    @DisplayName("E2.2, Grenzwert: givenDate morgen (22.11.2026) → 400 DATE_IN_FUTURE, Status unverändert")
    void givenTomorrow() {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");

        assertFieldError(give(anna, id(gift), "2026-11-22"), "givenDate", "DATE_IN_FUTURE");
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("QZ-17 Silvester: 31.12. 23:30 UTC ist in Wien schon der 01.01.2027 → givenDate 01.01.2027 erlaubt")
    void givenOnNewYearViennaNotUtc() {
        JsonNode gift = giftInStatus(anna, "READY");
        clock.setInstant(Instant.parse("2026-12-31T23:30:00Z"));

        assertThat(ok(give(anna, id(gift), "2027-01-01"), "verschenken")
                        .path("givenDate")
                        .asString())
                .isEqualTo("2027-01-01");
    }

    @ParameterizedTest(name = "Body {0}")
    @ValueSource(strings = {"{}", "{\"givenDate\": null}", "{\"reaction\": 3}"})
    @DisplayName("Vertrag GiveRequest (givenDate Pflicht): fehlt oder null → 400 REQUIRED")
    void givenDateRequired(String body) {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");

        assertFieldError(anna.post(giftPath(id(gift)) + "/give", body), "givenDate", "REQUIRED");
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @ParameterizedTest(name = "reaction {0}")
    @ValueSource(ints = {0, 6})
    @DisplayName("Vertrag GiveRequest reaction 1–5: außerhalb → 400 OUT_OF_RANGE")
    void reactionOutOfRange(int reaction) {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");

        assertFieldError(give(anna, id(gift), giveBody("2026-11-21", reaction, null)), "reaction", "OUT_OF_RANGE");
    }

    @Test
    @DisplayName("QZ-08: Idee mit occasionId eines anderen Kontos → 400 UNKNOWN_REFERENCE an occasionId")
    void occasionOfOtherAccount() {
        JsonNode idea = giftInStatus(anna, "IDEA");

        assertFieldError(
                give(anna, id(idea), giveBody("2026-11-21", null, christmasId(bert))),
                "occasionId",
                "UNKNOWN_REFERENCE");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: vergangenes Geschenk mit givenDate in der Zukunft → 400 vor 409")
    void validationBeforeTransition() {
        JsonNode given = giftInStatus(anna, "GIVEN");

        assertFieldError(give(anna, id(given), "2026-11-22"), "givenDate", "DATE_IN_FUTURE");
    }

    @Test
    @DisplayName("QZ-08, Vertrag giveGift NOT_FOUND: Eintrag eines anderen Kontos → 404, auch mit ungültigem Body"
            + " (404 vor 400)")
    void otherAccount() {
        JsonNode bertsGift = giftInStatus(bert, "IN_PROGRESS");

        assertProblem(give(anna, id(bertsGift), Map.of()), 404, "NOT_FOUND");
        assertProblem(give(anna, id(bertsGift), "2026-11-21"), 404, "NOT_FOUND");
        assertProblem(give(anna, UUID.randomUUID().toString(), "2026-11-21"), 404, "NOT_FOUND");
        assertThat(getGift(bert, id(bertsGift))).isEqualTo(bertsGift);
    }
}
