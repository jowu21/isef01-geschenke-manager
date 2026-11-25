// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertFieldErrors;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Einträge: {@code POST /gifts} (E8.1 Idee schnell speichern, E4.1 „geplant für“, E2.1 vergangenes Geschenk direkt
 * erfassen, E12.4 Reaktion). Ohne {@code givenDate} entsteht eine Idee mit Aufgabe „Besorgen“, mit {@code givenDate}
 * (höchstens heute, Europe/Vienna) ein vergangenes Geschenk ohne Aufgabe. Standard-„Heute“: 21.11.2026, 12:00 Wien.
 */
@IntegrationTest
@DisplayName("Einträge: anlegen")
class CreateGiftTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- Idee

    @Test
    @DisplayName("E8.1, ENT-01: nur Person und Titel → 201 IDEA mit offener Aufgabe „Besorgen“, ohne Anlass;"
            + " createdAt aus der Uhr in UTC; beim erneuten Laden gleich")
    void ideaWithRequiredFieldsOnly() {
        String person = personWithoutBirthday(anna, "Max");

        ApiResponse response =
                anna.post(GIFTS, GiftBody.create(person, "Kochbuch").toMap());

        assertThat(response.status()).as("%s", response).isEqualTo(201);
        JsonNode gift = response.json();
        assertGiftSchema(gift);
        assertThat(gift.path("personId").asString()).isEqualTo(person);
        assertThat(gift.path("status").asString()).isEqualTo("IDEA");
        assertThat(gift.path("title").asString()).isEqualTo("Kochbuch");
        for (String field :
                List.of("description", "url", "occasionId", "occasionName", "plannedDate", "givenDate", "reaction")) {
            assertNullField(gift, field);
        }
        assertThat(taskTexts(gift)).containsExactly(DEFAULT_TASK);
        assertThat(taskDone(gift)).containsExactly(false);
        OffsetDateTime createdAt = OffsetDateTime.parse(gift.path("createdAt").asString());
        assertThat(createdAt.getOffset()).as("createdAt in UTC").isEqualTo(ZoneOffset.UTC);
        assertThat(createdAt.toInstant()).isEqualTo(Instant.parse("2026-11-21T11:00:00Z"));
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("E8.2, E4.1: Idee mit Beschreibung, Link und „geplant für“ Weihnachten → plannedDate 24.12.2026,"
            + " occasionName Weihnachten")
    void ideaWithAllFields() {
        String person = personWithoutBirthday(anna, "Max");

        JsonNode gift = createGift(
                anna,
                GiftBody.create(person, "Kochbuch")
                        .description("Levante")
                        .url("https://example.org/buch")
                        .occasionId(christmasId(anna))
                        .set("tagIds", List.of()));

        assertThat(gift.path("description").asString()).isEqualTo("Levante");
        assertThat(gift.path("url").asString()).isEqualTo("https://example.org/buch");
        assertThat(gift.path("occasionId").asString()).isEqualTo(christmasId(anna));
        assertThat(gift.path("occasionName").asString()).isEqualTo("Weihnachten");
        assertThat(gift.path("plannedDate").asString()).isEqualTo("2026-12-24");
        assertThat(gift.path("status").asString()).isEqualTo("IDEA");
    }

    @Test
    @DisplayName("E4.1, Regel Backend: „geplant für“ Geburtstag ohne Zuweisung der Person → plannedDate = nächster"
            + " Geburtstag; 29.02.2000 → 28.02.2027")
    void ideaForBirthdayWithoutAssignment() {
        String person = personWithBirthday(anna, "Max", 29, 2, 2000);

        JsonNode gift = createIdea(anna, person, "Buch", birthdayId(anna));

        assertThat(gift.path("plannedDate").asString()).isEqualTo("2027-02-28");
        assertThat(gift.path("occasionName").asString()).isEqualTo("Geburtstag");
    }

    @Test
    @DisplayName("Vertrag createGift NO_BIRTHDAY: „geplant für“ Geburtstag bei Person ohne Geburtstag → 409, kein"
            + " Eintrag")
    void ideaForBirthdayWithoutBirthday() {
        String person = personWithoutBirthday(anna, "Max");

        assertProblem(
                anna.post(
                        GIFTS,
                        GiftBody.create(person, "Buch")
                                .occasionId(birthdayId(anna))
                                .toMap()),
                409,
                "NO_BIRTHDAY");
        assertThat(listGifts(anna)).isEmpty();
    }

    @Test
    @DisplayName("Regel Backend: Idee für vorbeigegangenen einmaligen Anlass ist erlaubt → plannedDate null")
    void ideaForPastOnceOccasion() {
        String person = personWithoutBirthday(anna, "Max");
        String past = createOccasion(anna, "Gestern", "2026-11-20", "ONCE");

        JsonNode gift = createIdea(anna, person, "Buch", past);

        assertThat(gift.path("occasionId").asString()).isEqualTo(past);
        assertNullField(gift, "plannedDate");
    }

    @Test
    @DisplayName("Vertrag Konventionen: Felder, die nur der Server setzt (id, status, tasks, plannedDate, imageUrl,"
            + " createdAt, occasionName), werden ignoriert")
    void serverFieldsAreIgnored() {
        String person = personWithoutBirthday(anna, "Max");
        String foreignId = UUID.randomUUID().toString();

        JsonNode gift = createGift(
                anna,
                GiftBody.create(person, "Buch")
                        .set("id", foreignId)
                        .set("status", "READY")
                        .set("tasks", List.of())
                        .set("plannedDate", "2026-12-01")
                        .set("imageUrl", "https://example.org/bild.webp")
                        .set("createdAt", "2000-01-01T00:00:00Z")
                        .set("occasionName", "Erfunden"));

        assertThat(id(gift)).isNotEqualTo(foreignId);
        assertThat(gift.path("status").asString()).isEqualTo("IDEA");
        assertThat(taskTexts(gift)).containsExactly(DEFAULT_TASK);
        assertNullField(gift, "plannedDate");
        assertNullField(gift, "occasionName");
        assertGiftSchema(gift);
        assertThat(OffsetDateTime.parse(gift.path("createdAt").asString()).getYear())
                .isEqualTo(2026);
    }

    @Test
    @DisplayName("Regel Backend (wie Personen): Titel und Beschreibung werden getrimmt, leere Beschreibung wird null")
    void valuesAreTrimmed() {
        String person = personWithoutBirthday(anna, "Max");

        JsonNode gift = createGift(anna, GiftBody.create(person, "  Buch  ").description("   "));

        assertThat(gift.path("title").asString()).isEqualTo("Buch");
        assertNullField(gift, "description");
    }

    // ---------------------------------------------------------------- vergangenes Geschenk (E2.1)

    @Test
    @DisplayName("E2.1, E12.4: givenDate heute mit Reaktion → 201 GIVEN ohne Aufgaben, plannedDate null")
    void givenToday() {
        String person = personWithoutBirthday(anna, "Max");

        JsonNode gift = createGift(
                anna,
                GiftBody.create(person, "Tasse")
                        .occasionId(christmasId(anna))
                        .givenDate("2026-11-21")
                        .reaction(5));

        assertThat(gift.path("status").asString()).isEqualTo("GIVEN");
        assertThat(gift.path("givenDate").asString()).isEqualTo("2026-11-21");
        assertThat(gift.path("reaction").asInt()).isEqualTo(5);
        assertThat(gift.path("occasionName").asString()).isEqualTo("Weihnachten");
        assertNullField(gift, "plannedDate");
        assertEmptyList(gift.path("tasks"));
        assertGiftSchema(gift);
    }

    @Test
    @DisplayName("Vertrag createOccasion: vergangenes Geschenk zu einem vorbeigegangenen einmaligen Anlass → 201")
    void givenForPastOnceOccasion() {
        String person = personWithoutBirthday(anna, "Max");
        String past = createOccasion(anna, "Hochzeit Eva", "2025-06-14", "ONCE");

        JsonNode gift = createGift(
                anna, GiftBody.create(person, "Vase").occasionId(past).givenDate("2025-06-14"));

        assertThat(gift.path("occasionName").asString()).isEqualTo("Hochzeit Eva");
        assertNullField(gift, "plannedDate");
    }

    @Test
    @DisplayName("E2.1, Grenzwert: givenDate morgen (22.11.2026) → 400 DATE_IN_FUTURE an givenDate, kein Eintrag")
    void givenTomorrow() {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(GiftBody.create(person, "Tasse").givenDate("2026-11-22"), "givenDate", "DATE_IN_FUTURE");
    }

    @Test
    @DisplayName("QZ-17 Silvester: 31.12. 23:30 UTC ist in Wien schon der 01.01.2027 → givenDate 01.01.2027 erlaubt")
    void givenOnNewYearViennaNotUtc() {
        String person = personWithoutBirthday(anna, "Max");
        clock.setInstant(Instant.parse("2026-12-31T23:30:00Z"));

        JsonNode gift = createGift(anna, GiftBody.create(person, "Sekt").givenDate("2027-01-01"));

        assertThat(gift.path("givenDate").asString()).isEqualTo("2027-01-01");
    }

    @Test
    @DisplayName("QZ-17 Sommerzeit (UTC+2): 14.07. 21:30 UTC = 23:30 Wien → givenDate 15.07. noch Zukunft;"
            + " 22:30 UTC = 15.07. 00:30 Wien → erlaubt")
    void givenDateInSummerTime() {
        String person = personWithoutBirthday(anna, "Max");

        clock.setInstant(Instant.parse("2026-07-14T21:30:00Z"));
        assertRejected(GiftBody.create(person, "Eis").givenDate("2026-07-15"), "givenDate", "DATE_IN_FUTURE");

        clock.setInstant(Instant.parse("2026-07-14T22:30:00Z"));
        assertThat(createGift(anna, GiftBody.create(person, "Eis").givenDate("2026-07-15"))
                        .path("givenDate")
                        .asString())
                .isEqualTo("2026-07-15");
    }

    @Test
    @DisplayName(
            "Regel Backend: vergangenes Geschenk zum Geburtstag braucht kein Geburtsdatum → 201, kein" + " NO_BIRTHDAY")
    void givenForBirthdayWithoutBirthday() {
        String person = personWithoutBirthday(anna, "Max");

        JsonNode gift = createGift(
                anna,
                GiftBody.create(person, "Tasse").occasionId(birthdayId(anna)).givenDate("2026-04-03"));

        assertThat(gift.path("status").asString()).isEqualTo("GIVEN");
        assertThat(gift.path("occasionId").asString()).isEqualTo(birthdayId(anna));
        assertThat(gift.path("occasionName").asString()).isEqualTo("Geburtstag");
        assertNullField(gift, "plannedDate");
    }

    // ---------------------------------------------------------------- Reaktion (E12.4)

    @Test
    @DisplayName("Vertrag createGift: reaction ohne givenDate → 400 NOT_ALLOWED an reaction, kein Eintrag")
    void reactionWithoutGivenDate() {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(GiftBody.create(person, "Tasse").reaction(3), "reaction", "NOT_ALLOWED");
    }

    @ParameterizedTest(name = "reaction {0}")
    @ValueSource(ints = {0, 6, -1})
    @DisplayName("Vertrag GiftCreate reaction 1–5: außerhalb → 400 OUT_OF_RANGE an reaction")
    void reactionOutOfRange(int reaction) {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(
                GiftBody.create(person, "Tasse").givenDate("2026-11-01").reaction(reaction),
                "reaction",
                "OUT_OF_RANGE");
    }

    @ParameterizedTest(name = "reaction {0}")
    @ValueSource(ints = {1, 5})
    @DisplayName("Vertrag GiftCreate reaction, Grenzwerte: 1 und 5 erlaubt")
    void reactionBoundaries(int reaction) {
        String person = personWithoutBirthday(anna, "Max");

        JsonNode gift = createGift(
                anna, GiftBody.create(person, "Tasse").givenDate("2026-11-01").reaction(reaction));

        assertThat(gift.path("reaction").asInt()).isEqualTo(reaction);
    }

    // ---------------------------------------------------------------- Eingabefehler

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"title, fehlt", "title, null", "title, nur Leerzeichen", "personId, fehlt", "personId, null"})
    @DisplayName("E8.1 (Pflicht Titel und Person): fehlt, null oder leer → 400 REQUIRED, kein Eintrag")
    void requiredFields(String field, String variant) {
        String person = personWithoutBirthday(anna, "Max");
        GiftBody body = GiftBody.create(person, "Buch");
        switch (variant) {
            case "fehlt" -> body.without(field);
            case "null" -> body.set(field, null);
            case "nur Leerzeichen" -> body.set(field, "   ");
            default -> throw new IllegalArgumentException(variant);
        }

        assertRejected(body, field, "REQUIRED");
    }

    @ParameterizedTest(name = "{0} mit {1} Zeichen → {2}")
    @CsvSource({"title, 201, TOO_LONG", "description, 2001, TOO_LONG"})
    @DisplayName("Vertrag GiftCreate maxLength: Titel 201 und Beschreibung 2001 → TOO_LONG")
    void tooLong(String field, int length, String code) {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(GiftBody.create(person, "Buch").set(field, "x".repeat(length)), field, code);
    }

    @Test
    @DisplayName("Vertrag GiftCreate maxLength, Grenzwerte: Titel 200, Beschreibung 2000, Link 2000 Zeichen erlaubt")
    void maxLengthsAllowed() {
        String person = personWithoutBirthday(anna, "Max");
        String url = "https://example.org/" + "x".repeat(2000 - "https://example.org/".length());

        JsonNode gift = createGift(
                anna,
                GiftBody.create(person, "t".repeat(200))
                        .description("d".repeat(2000))
                        .url(url));

        assertThat(gift.path("title").asString()).hasSize(200);
        assertThat(gift.path("description").asString()).hasSize(2000);
        assertThat(gift.path("url").asString()).isEqualTo(url);
    }

    @ParameterizedTest(name = "url {0} → {1}")
    @CsvSource({
        "ftp://example.org/x, INVALID_URL",
        "example.org, INVALID_URL",
        "javascript:alert(1), INVALID_URL",
        "LANG, TOO_LONG"
    })
    @DisplayName("Vertrag GiftCreate url (nur http/https, höchstens 2000): sonst 400 INVALID_URL bzw. TOO_LONG")
    void invalidUrl(String url, String code) {
        String person = personWithoutBirthday(anna, "Max");
        String value = url.equals("LANG") ? "https://example.org/" + "x".repeat(1981) : url;

        assertRejected(GiftBody.create(person, "Buch").url(value), "url", code);
    }

    @Test
    @DisplayName("QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Person unbekannt oder von bert → 400 an personId")
    void unknownPerson() {
        String bertsPerson = personWithoutBirthday(bert, "Berts Max");

        assertRejected(GiftBody.create(UUID.randomUUID().toString(), "Buch"), "personId", "UNKNOWN_REFERENCE");
        assertRejected(GiftBody.create(bertsPerson, "Buch"), "personId", "UNKNOWN_REFERENCE");
        assertThat(listGifts(bert)).isEmpty();
    }

    @Test
    @DisplayName("QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Anlass unbekannt oder von bert → 400 an occasionId")
    void unknownOccasion() {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(
                GiftBody.create(person, "Buch").occasionId(UUID.randomUUID().toString()),
                "occasionId",
                "UNKNOWN_REFERENCE");
        assertRejected(
                GiftBody.create(person, "Buch").occasionId(christmasId(bert)), "occasionId", "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("Regel Backend (Tags noch nicht umgesetzt): jede Tag-ID → 400 UNKNOWN_REFERENCE an tagIds[0]")
    void unknownTagId() {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(
                GiftBody.create(person, "Buch")
                        .set("tagIds", List.of(UUID.randomUUID().toString())),
                "tagIds[0]",
                "UNKNOWN_REFERENCE");
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            {"personId": "abc", "title": "Buch"}                                      | personId   | MALFORMED
            {"personId": "PERSON", "title": "Buch", "givenDate": "21.11.2026"}        | givenDate  | MALFORMED
            {"personId": "PERSON", "title": "Buch", "givenDate": "2026-02-29"}        | givenDate  | INVALID_DATE
            {"personId": "PERSON", "title": "Buch", "givenDate": "2026-11-01", "reaction": "5"} | reaction | MALFORMED
            {"personId": "PERSON", "title": "Buch", "occasionId": "abc"}              | occasionId | MALFORMED
            """)
    @DisplayName("Vertrag Problem: falsches Format → MALFORMED, Datum, das es nicht gibt → INVALID_DATE; kein Eintrag")
    void malformedValues(String body, String field, String code) {
        String person = personWithoutBirthday(anna, "Max");

        assertFieldError(anna.post(GIFTS, body.replace("PERSON", person)), field, code);
        assertThat(listGifts(anna)).isEmpty();
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: Titel leer und Geburtstag ohne Geburtsdatum → 400 vor 409")
    void validationBeforeNoBirthday() {
        String person = personWithoutBirthday(anna, "Max");

        assertRejected(GiftBody.create(person, "").occasionId(birthdayId(anna)), "title", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Problem: mehrere Fehler zugleich stehen alle in errors[]")
    void severalErrors() {
        String person = personWithoutBirthday(anna, "Max");

        assertFieldErrors(
                anna.post(
                        GIFTS,
                        GiftBody.create(person, "").url("ftp://x").reaction(3).toMap()),
                "title:REQUIRED",
                "url:INVALID_URL",
                "reaction:NOT_ALLOWED");
    }

    // ---------------------------------------------------------------- Anmeldung

    @Test
    @DisplayName("R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED")
    void withoutLogin() {
        String person = personWithoutBirthday(anna, "Max");
        ApiClient guest = new ApiClient(port);
        guest.fetchCsrf();

        assertProblem(guest.post(GIFTS, GiftBody.create(person, "Buch").toMap()), 401, "NOT_AUTHENTICATED");
        assertThat(listGifts(anna)).isEmpty();
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: anlegen ohne Token → 403, kein Eintrag")
    void withoutCsrfToken() {
        String person = personWithoutBirthday(anna, "Max");
        anna.useNoCsrfToken();

        assertProblem(anna.post(GIFTS, GiftBody.create(person, "Buch").toMap()), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(listGifts(anna)).isEmpty();
    }

    // ---------------------------------------------------------------- Hilfen

    /** Erwartet genau diesen Feldfehler und prüft, dass kein Eintrag entstanden ist. */
    private void assertRejected(GiftBody body, String field, String code) {
        assertFieldError(anna.post(GIFTS, body.toMap()), field, code);
        assertThat(listGifts(anna)).as("kein Eintrag entstanden").isEmpty();
    }
}
