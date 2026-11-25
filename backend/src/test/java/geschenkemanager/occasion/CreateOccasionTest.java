// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertFieldErrors;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Eigene Anlässe: {@code POST /occasions} (E3.2: Name, Datum, jährlich oder einmalig). {@code nextDate} ist das nächste
 * Vorkommen ab heute (Europe/Vienna), bei vorbeigegangenem einmaligem Anlass {@code null}; ein jährlicher Anlass am
 * 29.02. gilt in Jahren ohne Schalttag am 28.02. Standard-„Heute“: 21.11.2026.
 */
@IntegrationTest
@DisplayName("Anlässe: eigenen Anlass anlegen")
class CreateOccasionTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- Erfolg

    @Test
    @DisplayName("E3.2: jährlicher Anlass → 201 CUSTOM mit allen Feldern, ohne Personen; beim erneuten Laden gleich")
    void createYearly() {
        ApiResponse response = anna.post(
                OCCASIONS,
                OccasionBody.of("Hochzeitstag", "2015-06-20", "YEARLY").toMap());

        assertThat(response.status()).as("%s", response).isEqualTo(201);
        JsonNode occasion = response.json();
        assertOccasionSchema(occasion);
        assertThat(occasion.path("kind").asString()).isEqualTo("CUSTOM");
        assertThat(occasion.path("name").asString()).isEqualTo("Hochzeitstag");
        assertThat(occasion.path("date").asString()).isEqualTo("2015-06-20");
        assertThat(occasion.path("recurrence").asString()).isEqualTo("YEARLY");
        assertThat(occasion.path("nextDate").asString()).isEqualTo("2027-06-20");
        assertEmptyList(occasion.path("personIds"));
        assertThat(getOccasion(anna, id(occasion))).isEqualTo(occasion);
    }

    @ParameterizedTest(name = "{1} {0} → nextDate {2}")
    @CsvSource({
        "2026-11-21, ONCE,   2026-11-21",
        "2026-11-20, ONCE,",
        "2026-11-22, ONCE,   2026-11-22",
        "2019-11-21, YEARLY, 2026-11-21",
        "2019-11-20, YEARLY, 2027-11-20",
        "2030-01-05, YEARLY, 2027-01-05",
        "2024-02-29, YEARLY, 2027-02-28"
    })
    @DisplayName("E3.2, Vertrag Occasion nextDate (heute 21.11.2026): ONCE heute/morgen = Datum, gestern → null;"
            + " YEARLY nach Tag und Monat ab heute, auch bei Jahr in der Zukunft; 29.02. → 28.02.2027")
    void nextDateBoundaries(String date, String recurrence, String expectedNextDate) {
        JsonNode occasion = createOccasion(anna, OccasionBody.of("Anlass", date, recurrence));

        assertThat(occasion.path("date").asString()).isEqualTo(date);
        if (expectedNextDate == null) {
            assertNullField(occasion, "nextDate");
        } else {
            assertThat(occasion.path("nextDate").asString()).isEqualTo(expectedNextDate);
        }
    }

    @Test
    @DisplayName("QZ-17, Regel Backend 29.02.: jährlich am 29.02. → am 28.02.2027 ist nextDate heute, ab 01.03.2027"
            + " der 29.02.2028 (wird bei jedem Abruf neu berechnet)")
    void leapDayYearlyAcrossYears() {
        String id = createOccasion(anna, "Schalttag", "2024-02-29", "YEARLY");

        clock.setToday(LocalDate.of(2027, 2, 28));
        assertThat(getOccasion(anna, id).path("nextDate").asString()).isEqualTo("2027-02-28");

        clock.setToday(LocalDate.of(2027, 3, 1));
        assertThat(getOccasion(anna, id).path("nextDate").asString()).isEqualTo("2028-02-29");
    }

    @Test
    @DisplayName("Regel Backend 29.02. im Schaltjahr: am 28.02.2028 ist nextDate der 29.02.2028, ab 01.03.2028 der"
            + " 28.02.2029")
    void leapDayYearlyInLeapYear() {
        String id = createOccasion(anna, "Schalttag", "2024-02-29", "YEARLY");

        clock.setToday(LocalDate.of(2028, 2, 28));
        assertThat(getOccasion(anna, id).path("nextDate").asString()).isEqualTo("2028-02-29");

        clock.setToday(LocalDate.of(2028, 3, 1));
        assertThat(getOccasion(anna, id).path("nextDate").asString()).isEqualTo("2029-02-28");
    }

    @Test
    @DisplayName("QZ-17 Zeitzone: 21.11. 23:30 UTC ist in Wien schon der 22.11. → ONCE am 21.11. vorbei (null),"
            + " ONCE am 22.11. heute")
    void onceAtMidnightViennaNotUtc() {
        clock.setInstant(Instant.parse("2026-11-21T23:30:00Z"));

        assertNullField(createOccasion(anna, OccasionBody.of("Gestern in Wien", "2026-11-21", "ONCE")), "nextDate");
        assertThat(createOccasion(anna, OccasionBody.of("Heute in Wien", "2026-11-22", "ONCE"))
                        .path("nextDate")
                        .asString())
                .isEqualTo("2026-11-22");
    }

    @Test
    @DisplayName(
            "QZ-17 Silvester: 31.12. 23:30 UTC ist in Wien schon 2027 → YEARLY am 31.12. hat nextDate" + " 31.12.2027")
    void yearlyOnNewYearsEveViennaNotUtc() {
        String id = createOccasion(anna, "Silvester", "2020-12-31", "YEARLY");

        clock.setInstant(Instant.parse("2026-12-31T23:30:00Z"));

        assertThat(getOccasion(anna, id).path("nextDate").asString()).isEqualTo("2027-12-31");
    }

    @Test
    @DisplayName("Vertrag Konventionen: Felder, die nur der Server setzt (id, kind, nextDate, personIds), werden"
            + " ignoriert – kein zweiter Geburtstag über kind")
    void serverFieldsAreIgnored() {
        String foreignId = UUID.randomUUID().toString();
        String person = personWithoutBirthday(anna, "Max");

        JsonNode occasion = createOccasion(
                anna,
                OccasionBody.of("Wichteln", "2026-12-18", "ONCE")
                        .set("id", foreignId)
                        .set("kind", "BIRTHDAY")
                        .set("nextDate", "2000-01-01")
                        .set("personIds", List.of(person)));

        assertThat(id(occasion)).isNotEqualTo(foreignId);
        assertThat(occasion.path("kind").asString()).isEqualTo("CUSTOM");
        assertThat(occasion.path("nextDate").asString()).isEqualTo("2026-12-18");
        assertEmptyList(occasion.path("personIds"));
        assertThat(listOccasions(anna))
                .extracting(o -> o.path("kind").asString())
                .containsOnlyOnce("BIRTHDAY");
    }

    @Test
    @DisplayName("Regel Backend (wie Personen): Name wird getrimmt")
    void nameIsTrimmed() {
        JsonNode occasion = createOccasion(anna, OccasionBody.of("  Wichteln  ", "2026-12-18", "ONCE"));

        assertThat(occasion.path("name").asString()).isEqualTo("Wichteln");
    }

    // ---------------------------------------------------------------- Eingabefehler

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "name, fehlt",
        "name, null",
        "name, nur Leerzeichen",
        "date, fehlt",
        "date, null",
        "recurrence, fehlt",
        "recurrence, null"
    })
    @DisplayName("Vertrag OccasionInput (name, date, recurrence Pflicht): fehlt, null oder leer → 400 REQUIRED,"
            + " kein Anlass")
    void requiredFields(String field, String variant) {
        OccasionBody body = OccasionBody.of("Wichteln", "2026-12-18", "ONCE");
        switch (variant) {
            case "fehlt" -> body.without(field);
            case "null" -> body.set(field, null);
            case "nur Leerzeichen" -> body.set(field, "   ");
            default -> throw new IllegalArgumentException(variant);
        }

        assertRejected(body, field, "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Problem: leeres Objekt → alle drei Pflichtfelder in errors[]")
    void emptyObject() {
        assertFieldErrors(anna.post(OCCASIONS, "{}"), "name:REQUIRED", "date:REQUIRED", "recurrence:REQUIRED");
        assertThat(customOccasions(anna)).isEmpty();
    }

    @Test
    @DisplayName("Vertrag OccasionInput maxLength: Name 201 → TOO_LONG; 200 erlaubt")
    void nameLength() {
        assertRejected(OccasionBody.of("x".repeat(201), "2026-12-18", "ONCE"), "name", "TOO_LONG");
        assertThat(createOccasion(anna, OccasionBody.of("x".repeat(200), "2026-12-18", "ONCE"))
                        .path("name")
                        .asString())
                .hasSize(200);
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource(delimiter = '|', textBlock = """
            {"name": "A", "date": "2025-02-29", "recurrence": "YEARLY"} | date       | INVALID_DATE
            {"name": "A", "date": "2026-04-31", "recurrence": "ONCE"}   | date       | INVALID_DATE
            {"name": "A", "date": "18.12.2026", "recurrence": "ONCE"}   | date       | MALFORMED
            {"name": "A", "date": "2026-12-18", "recurrence": "MONTHLY"} | recurrence | MALFORMED
            {"name": 123, "date": "2026-12-18", "recurrence": "ONCE"}   | name       | MALFORMED
            """)
    @DisplayName("Vertrag OccasionInput: Datum, das es nicht gibt → INVALID_DATE; falsches Format, unbekannte"
            + " Wiederholung oder falscher Typ → MALFORMED; kein Anlass")
    void invalidValues(String body, String field, String code) {
        assertFieldError(anna.post(OCCASIONS, body), field, code);
        assertThat(customOccasions(anna)).isEmpty();
    }

    @Test
    @DisplayName("Regel Backend (wie Personen): Steuerzeichen (Nullzeichen) im Namen → 400 MALFORMED")
    void controlCharacterInName() {
        assertRejected(OccasionBody.of("Wich\u0000teln", "2026-12-18", "ONCE"), "name", "MALFORMED");
    }

    // ---------------------------------------------------------------- Anmeldung, Konten

    @Test
    @DisplayName("QZ-08: ein Anlass von anna erscheint nicht bei bert und ist für ihn nicht lesbar (404)")
    void otherAccountDoesNotSeeIt() {
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");

        assertThat(customOccasions(bert)).isEmpty();
        assertProblem(bert.get(occasionPath(id)), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED")
    void withoutLogin() {
        ApiClient guest = new ApiClient(port);
        guest.fetchCsrf();

        assertProblem(
                guest.post(
                        OCCASIONS,
                        OccasionBody.of("Wichteln", "2026-12-18", "ONCE").toMap()),
                401,
                "NOT_AUTHENTICATED");
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: anlegen ohne Token → 403, kein Anlass")
    void withoutCsrfToken() {
        anna.useNoCsrfToken();

        assertProblem(
                anna.post(
                        OCCASIONS,
                        OccasionBody.of("Wichteln", "2026-12-18", "ONCE").toMap()),
                403,
                "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(customOccasions(anna)).isEmpty();
    }

    // ---------------------------------------------------------------- Hilfen

    /** Erwartet genau diesen Feldfehler und prüft, dass kein Anlass entstanden ist. */
    private void assertRejected(OccasionBody body, String field, String code) {
        assertFieldError(anna.post(OCCASIONS, body.toMap()), field, code);
        assertThat(customOccasions(anna)).as("kein Anlass entstanden").isEmpty();
    }
}
