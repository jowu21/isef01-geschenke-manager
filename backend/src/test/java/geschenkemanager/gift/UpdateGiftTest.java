// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Einträge: {@code PUT /gifts/{id}} (E8.2, E4.1). Alle Schlüssel Pflicht; {@code personId} nicht änderbar; je Status
 * erlaubte Werte (Verstoß → 400 {@code NOT_ALLOWED}); vorbeigegangener einmaliger Anlass bei
 * {@code IN_PROGRESS}/{@code READY} → 409 {@code OCCASION_IN_PAST}; Geburtstag ohne Geburtsdatum → 409
 * {@code NO_BIRTHDAY}. Der Status selbst ändert sich durch PUT nie.
 */
@IntegrationTest
@DisplayName("Einträge: ändern")
class UpdateGiftTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- Idee

    @Test
    @DisplayName("E8.2, E4.1: Idee – Titel, Beschreibung, Link und „geplant für“ ändern → 200, beim Laden gleich;"
            + " Aufgaben, personId und createdAt bleiben")
    void updateIdea() {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode idea = createIdea(anna, person, "Buch");

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.update("Kochbuch")
                                .description("Levante")
                                .url("http://example.org")
                                .occasionId(christmasId(anna))
                                .toMap()),
                "ändern");

        assertThat(updated.path("title").asString()).isEqualTo("Kochbuch");
        assertThat(updated.path("description").asString()).isEqualTo("Levante");
        assertThat(updated.path("url").asString()).isEqualTo("http://example.org");
        assertThat(updated.path("occasionId").asString()).isEqualTo(christmasId(anna));
        assertThat(updated.path("plannedDate").asString()).isEqualTo("2026-12-24");
        assertThat(updated.path("status").asString()).isEqualTo("IDEA");
        assertThat(updated.path("tasks")).isEqualTo(idea.path("tasks"));
        assertThat(updated.path("personId").asString()).isEqualTo(person);
        assertThat(updated.path("createdAt")).isEqualTo(idea.path("createdAt"));
        assertThat(getGift(anna, id(idea))).isEqualTo(updated);
        assertGiftSchema(updated);
    }

    @Test
    @DisplayName("E4.1: Idee – „geplant für“ mit null wieder lösen, Beschreibung und Link mit null leeren")
    void clearIdeaFields() {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode idea = createGift(
                anna,
                GiftBody.create(person, "Buch")
                        .description("alt")
                        .url("https://example.org")
                        .occasionId(christmasId(anna)));

        JsonNode updated =
                ok(anna.put(giftPath(id(idea)), GiftBody.update("Buch").toMap()), "ändern");

        for (String field : List.of("description", "url", "occasionId", "occasionName", "plannedDate")) {
            assertNullField(updated, field);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"givenDate, 2026-11-01", "reaction, 3"})
    @DisplayName("Vertrag updateGift IDEA: givenDate und reaction müssen null sein → sonst 400 NOT_ALLOWED,"
            + " unverändert")
    void ideaRejectsGivenFields(String field, String value) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        Object typed = field.equals("reaction") ? Integer.valueOf(value) : value;

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).set(field, typed).toMap()),
                idea,
                field,
                "NOT_ALLOWED");
    }

    @Test
    @DisplayName("Regel Backend: Idee für vorbeigegangenen einmaligen Anlass planen ist erlaubt → plannedDate null")
    void ideaForPastOnce() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        String past = createOccasion(anna, "Gestern", "2026-11-20", "ONCE");

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).occasionId(past).toMap()),
                "ändern");

        assertThat(updated.path("occasionId").asString()).isEqualTo(past);
        assertNullField(updated, "plannedDate");
    }

    @Test
    @DisplayName("Vertrag updateGift NO_BIRTHDAY: Idee auf Geburtstag bei Person ohne Geburtstag → 409, unverändert")
    void ideaForBirthdayWithoutBirthday() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertProblem(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).occasionId(birthdayId(anna)).toMap()),
                409,
                "NO_BIRTHDAY");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
    }

    // ---------------------------------------------------------------- Geschenk (IN_PROGRESS, READY)

    @Test
    @DisplayName("E9.1: Geschenk – Anlass wechseln (Weihnachten → eigener jährlicher) → 200, Status bleibt,"
            + " plannedDate neu")
    void changeOccasionOfGift() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        String yearly = createOccasion(anna, "Namenstag", "2000-03-19", "YEARLY");

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).occasionId(yearly).toMap()),
                "ändern");

        assertThat(updated.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(updated.path("occasionId").asString()).isEqualTo(yearly);
        assertThat(updated.path("plannedDate").asString()).isEqualTo("2027-03-19");
    }

    @Test
    @DisplayName("ENT-01: PUT ändert den abgeleiteten Status nicht – READY bleibt READY")
    void readyStaysReady() {
        JsonNode gift = readyGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).title("Neuer Titel").toMap()),
                "ändern");

        assertThat(updated.path("status").asString()).isEqualTo("READY");
        assertThat(updated.path("tasks")).isEqualTo(gift.path("tasks"));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "IN_PROGRESS, occasionId, null",
        "READY,       occasionId, null",
        "IN_PROGRESS, givenDate,  2026-11-01",
        "READY,       reaction,   4"
    })
    @DisplayName("Vertrag updateGift IN_PROGRESS/READY: occasionId nicht null (zurück nur über revert), givenDate und"
            + " reaction null → sonst 400 NOT_ALLOWED, unverändert")
    void giftRejectsInvalidValues(String status, String field, String value) {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode gift = status.equals("READY")
                ? readyGift(anna, person, "Buch", christmasId(anna))
                : inProgressGift(anna, person, "Buch", christmasId(anna));
        Object typed = value.equals("null") ? null : field.equals("reaction") ? Integer.valueOf(value) : value;

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).set(field, typed).toMap()),
                gift,
                field,
                "NOT_ALLOWED");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"IN_PROGRESS", "READY"})
    @DisplayName("Vertrag updateGift OCCASION_IN_PAST: Geschenk auf vorbeigegangenen einmaligen Anlass (gestern) →"
            + " 409, unverändert")
    void giftToPastOnce(String status) {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode gift = status.equals("READY")
                ? readyGift(anna, person, "Buch", christmasId(anna))
                : inProgressGift(anna, person, "Buch", christmasId(anna));
        String past = createOccasion(anna, "Gestern", "2026-11-20", "ONCE");

        assertProblem(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).occasionId(past).toMap()),
                409,
                "OCCASION_IN_PAST");
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("Vertrag updateGift, Grenzwert: einmaliger Anlass heute ist nicht vorbei → 200")
    void giftToOnceToday() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        String today = createOccasion(anna, "Heute", "2026-11-21", "ONCE");

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).occasionId(today).toMap()),
                "ändern");

        assertThat(updated.path("plannedDate").asString()).isEqualTo("2026-11-21");
    }

    @Test
    @DisplayName("QZ-17: 21.11. 23:30 UTC ist in Wien der 22.11. → einmaliger Anlass am 21.11. ist vorbei (409)")
    void onceInPastViennaNotUtc() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        String once = createOccasion(anna, "Samstag", "2026-11-21", "ONCE");
        clock.setInstant(Instant.parse("2026-11-21T23:30:00Z"));

        assertProblem(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).occasionId(once).toMap()),
                409,
                "OCCASION_IN_PAST");
    }

    @Test
    @DisplayName("Vertrag updateGift NO_BIRTHDAY: Geschenk auf Geburtstag bei Person ohne Geburtstag → 409")
    void giftToBirthdayWithoutBirthday() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));

        assertProblem(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).occasionId(birthdayId(anna)).toMap()),
                409,
                "NO_BIRTHDAY");
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: Titel leer und vorbeigegangener Anlass → 400 vor 409")
    void validationBeforeOccasionInPast() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        String past = createOccasion(anna, "Gestern", "2026-11-20", "ONCE");

        assertFieldError(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).title("").occasionId(past).toMap()),
                "title",
                "REQUIRED");
    }

    // ---------------------------------------------------------------- vergangenes Geschenk

    @Test
    @DisplayName("E12.4: vergangenes Geschenk – givenDate und Reaktion ändern, Reaktion mit null leeren → 200")
    void updateGiven() {
        JsonNode given = createGift(
                anna,
                GiftBody.create(personWithoutBirthday(anna, "Max"), "Tasse")
                        .givenDate("2026-01-01")
                        .reaction(2));

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given)
                                .givenDate("2026-11-21")
                                .reaction(5)
                                .toMap()),
                "ändern");
        assertThat(updated.path("givenDate").asString()).isEqualTo("2026-11-21");
        assertThat(updated.path("reaction").asInt()).isEqualTo(5);
        assertThat(updated.path("status").asString()).isEqualTo("GIVEN");
        assertNullField(updated, "plannedDate");

        JsonNode cleared = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(updated).reaction(null).toMap()),
                "ändern");
        assertNullField(cleared, "reaction");
    }

    @ParameterizedTest(name = "givenDate {0} → {1}")
    @CsvSource({"2026-11-22, DATE_IN_FUTURE", "null, NOT_ALLOWED"})
    @DisplayName("Vertrag updateGift GIVEN: givenDate Pflicht und höchstens heute → morgen DATE_IN_FUTURE, null"
            + " NOT_ALLOWED; unverändert")
    void givenDateRules(String givenDate, String code) {
        JsonNode given = givenGift(anna, personWithoutBirthday(anna, "Max"), "Tasse", "2026-01-01");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given)
                                .givenDate(givenDate.equals("null") ? null : givenDate)
                                .toMap()),
                given,
                "givenDate",
                code);
    }

    @Test
    @DisplayName("Vertrag GiftUpdate reaction 1–5: 6 → 400 OUT_OF_RANGE")
    void reactionOutOfRange() {
        JsonNode given = givenGift(anna, personWithoutBirthday(anna, "Max"), "Tasse", "2026-01-01");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given).reaction(6).toMap()),
                given,
                "reaction",
                "OUT_OF_RANGE");
    }

    @Test
    @DisplayName("Regel Backend: bisheriger einmaliger Anlass inzwischen vorbei, occasionId unverändert – Titel"
            + " ändern → 200 (OCCASION_IN_PAST nur beim Wechsel auf einen vorbeigegangenen Anlass)")
    void titleChangeWhileOwnOnceOccasionPassed() {
        String once = createOccasion(anna, "Feier", "2026-11-28", "ONCE");
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", once);
        clock.setToday(LocalDate.of(2026, 11, 30));

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(gift)),
                        GiftBody.updateOf(gift).title("Neuer Titel").toMap()),
                "ändern");

        assertThat(updated.path("title").asString()).isEqualTo("Neuer Titel");
        assertThat(updated.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(updated.path("occasionId").asString()).isEqualTo(once);
        assertNullField(updated, "plannedDate");
    }

    @Test
    @DisplayName("Vertrag updateGift GIVEN (Anlass nicht eingeschränkt): occasionId wechseln, auf einen"
            + " vorbeigegangenen einmaligen Anlass legen und mit null lösen → jeweils 200")
    void givenOccasionChangeable() {
        JsonNode given = givenGift(anna, personWithoutBirthday(anna, "Max"), "Tasse", "2026-01-01");
        String past = createOccasion(anna, "Hochzeit Eva", "2025-06-14", "ONCE");

        JsonNode toChristmas = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given).occasionId(christmasId(anna)).toMap()),
                "Weihnachten");
        assertThat(toChristmas.path("occasionName").asString()).isEqualTo("Weihnachten");

        JsonNode toPast = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(toChristmas).occasionId(past).toMap()),
                "vorbei");
        assertThat(toPast.path("occasionId").asString()).isEqualTo(past);
        assertThat(toPast.path("occasionName").asString()).isEqualTo("Hochzeit Eva");
        assertThat(toPast.path("status").asString()).isEqualTo("GIVEN");

        JsonNode cleared = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(toPast).occasionId(null).toMap()),
                "lösen");
        assertNullField(cleared, "occasionId");
        assertNullField(cleared, "occasionName");
    }

    @Test
    @DisplayName("Regel Backend: GIVEN auf Geburtstag legen, Person ohne Geburtsdatum → 200, kein NO_BIRTHDAY")
    void givenToBirthdayWithoutBirthday() {
        JsonNode given = givenGift(anna, personWithoutBirthday(anna, "Max"), "Tasse", "2026-01-01");

        JsonNode updated = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given).occasionId(birthdayId(anna)).toMap()),
                "ändern");

        assertThat(updated.path("occasionId").asString()).isEqualTo(birthdayId(anna));
        assertNullField(updated, "plannedDate");
    }

    // ---------------------------------------------------------------- allgemein

    @ParameterizedTest(name = "{0} fehlt")
    @ValueSource(strings = {"title", "description", "url", "occasionId", "tagIds", "givenDate", "reaction"})
    @DisplayName("Vertrag GiftUpdate (alle Felder Pflicht): fehlender Schlüssel → 400 REQUIRED, unverändert")
    void missingKey(String field) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).without(field).toMap()),
                idea,
                field,
                "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag GiftUpdate: tagIds null statt [] → 400 REQUIRED")
    void tagIdsNull() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).set("tagIds", null).toMap()),
                idea,
                "tagIds",
                "REQUIRED");
    }

    @Test
    @DisplayName("Regel Backend (Tags noch nicht umgesetzt): Tag-ID beim Ändern → 400 UNKNOWN_REFERENCE an tagIds[0]")
    void unknownTagId() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea)
                                .set("tagIds", List.of(UUID.randomUUID().toString()))
                                .toMap()),
                idea,
                "tagIds[0]",
                "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("Vertrag updateGift NOT_CHANGEABLE: andere personId → 400 an personId; dieselbe personId ist erlaubt")
    void personIdNotChangeable() {
        String max = personWithoutBirthday(anna, "Max");
        String eva = personWithoutBirthday(anna, "Eva");
        JsonNode idea = createIdea(anna, max, "Buch");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).set("personId", eva).toMap()),
                idea,
                "personId",
                "NOT_CHANGEABLE");
        assertThat(ok(
                                anna.put(
                                        giftPath(id(idea)),
                                        GiftBody.updateOf(idea)
                                                .set("personId", max)
                                                .toMap()),
                                "gleich")
                        .path("personId")
                        .asString())
                .isEqualTo(max);
    }

    @Test
    @DisplayName("QZ-08: Anlass eines anderen Kontos → 400 UNKNOWN_REFERENCE an occasionId")
    void occasionOfOtherAccount() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertUnchangedAfter(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).occasionId(christmasId(bert)).toMap()),
                idea,
                "occasionId",
                "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("QZ-08, Vertrag updateGift NOT_FOUND: Eintrag eines anderen Kontos → 404, auch mit ungültigem Body"
            + " (404 vor 400); bei bert unverändert")
    void otherAccount() {
        JsonNode bertsIdea = createIdea(bert, personWithoutBirthday(bert, "Berts Max"), "Buch");

        assertProblem(anna.put(giftPath(id(bertsIdea)), GiftBody.update("").toMap()), 404, "NOT_FOUND");
        assertProblem(
                anna.put(giftPath(id(bertsIdea)), GiftBody.update("Gekapert").toMap()), 404, "NOT_FOUND");
        assertThat(getGift(bert, id(bertsIdea))).isEqualTo(bertsIdea);
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: ändern ohne Token → 403; R.4 ohne Anmeldung → 401; unverändert")
    void withoutCsrfOrLogin() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        ApiClient guest = new ApiClient(port);
        guest.fetchCsrf();

        assertProblem(guest.put(giftPath(id(idea)), GiftBody.update("Neu").toMap()), 401, "NOT_AUTHENTICATED");
        anna.useNoCsrfToken();
        assertProblem(anna.put(giftPath(id(idea)), GiftBody.update("Neu").toMap()), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
    }

    // ---------------------------------------------------------------- Hilfen

    /** Erwartet genau diesen Feldfehler und prüft, dass der Eintrag unverändert ist. */
    private void assertUnchangedAfter(ApiResponse response, JsonNode before, String field, String code) {
        assertFieldError(response, field, code);
        assertThat(getGift(anna, id(before))).as("unverändert").isEqualTo(before);
    }
}
