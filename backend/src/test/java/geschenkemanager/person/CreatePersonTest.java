// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertFieldErrors;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import geschenkemanager.testsupport.TestClock;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/**
 * Personen: {@code POST /persons} nach {@code openapi.yaml} (E1.1: Pflicht Name und
 * Beziehung, optional Geburtstag mit oder ohne Jahr und Notiz; E3.3: Zuweisung zu Anlässen; eine ungültige
 * Person wird auch über die API abgewiesen, und es entsteht kein Datensatz).
 */
@IntegrationTest
@DisplayName("Personen: anlegen")
class CreatePersonTest extends PersonApiTestBase {

    @Autowired
    TestClock clock;

    // ---------------------------------------------------------------- Erfolg

    @Test
    @DisplayName("E1.1: nur Name und Beziehung → 201 mit allen Feldern der Person")
    void createWithRequiredFieldsOnly() {
        ApiResponse response =
                anna.post(PERSONS, PersonBody.create("Oma Erna", "Großmutter").toMap());

        assertThat(response.status()).as("%s", response).isEqualTo(201);
        JsonNode person = response.json();
        assertThat(UUID.fromString(person.path("id").asString())).isNotNull();
        assertThat(person.path("name").asString()).isEqualTo("Oma Erna");
        assertThat(person.path("relation").asString()).isEqualTo("Großmutter");
        assertThat(person.path("birthday").isNull()).as("birthday null").isTrue();
        assertThat(person.path("note").isNull()).as("note null").isTrue();
        assertThat(person.path("age").isNull()).as("age null ohne Geburtstag").isTrue();
        assertEmptyList(person.path("tagIds"));
        assertPersonSchema(person);
    }

    @Test
    @DisplayName("E1.1: alle Felder → gespeichert und beim erneuten Laden gleich")
    void createWithAllFieldsAndReload() {
        JsonNode created = createPerson(
                anna,
                PersonBody.create("Max", "Bruder")
                        .birthday(3, 4, 1990)
                        .note("mag Kochbücher")
                        .occasionIds(List.of(christmasId(anna))));

        JsonNode reloaded =
                anna.get(PERSONS + "/" + created.path("id").asString()).json();

        assertThat(reloaded).isEqualTo(created);
        assertThat(reloaded.path("birthday").path("day").asInt()).isEqualTo(3);
        assertThat(reloaded.path("birthday").path("month").asInt()).isEqualTo(4);
        assertThat(reloaded.path("birthday").path("year").asInt()).isEqualTo(1990);
        assertThat(reloaded.path("note").asString()).isEqualTo("mag Kochbücher");
    }

    @Test
    @DisplayName("E1.1: Gleicher Name zweimal ist erlaubt (zwei verschiedene Personen)")
    void sameNameTwice() {
        String first = createPerson(anna, "Oma", "Großmutter väterlicherseits");
        String second = createPerson(anna, "Oma", "Großmutter mütterlicherseits");

        assertThat(second).isNotEqualTo(first);
        assertThat(listPersons(anna)).hasSize(2);
    }

    @Test
    @DisplayName("E1.1: Name und Beziehung werden getrimmt, leere Notiz wird null")
    void valuesAreTrimmed() {
        JsonNode person =
                createPerson(anna, PersonBody.create("  Max  ", "  Bruder ").note("   "));

        assertThat(person.path("name").asString()).isEqualTo("Max");
        assertThat(person.path("relation").asString()).isEqualTo("Bruder");
        assertThat(person.path("note").isNull())
                .as("Notiz nur aus Leerzeichen → null")
                .isTrue();
    }

    @Test
    @DisplayName("E1.1: Notiz wird getrimmt")
    void noteIsTrimmed() {
        JsonNode person = createPerson(anna, PersonBody.create("Max", "Bruder").note("  x  "));

        assertThat(person.path("note").asString()).isEqualTo("x");
    }

    @Test
    @DisplayName("Vertrag Konventionen: Felder, die nur der Server setzt (id, age, nextBirthday), werden ignoriert;"
            + " Regel Backend: ein unbekanntes Feld ebenso (kein Fehler, nicht in der Antwort)")
    void serverFieldsAreIgnored() {
        String foreignId = UUID.randomUUID().toString();
        JsonNode person = createPerson(
                anna,
                PersonBody.create("Max", "Bruder")
                        .set("id", foreignId)
                        .set("age", 99)
                        .set("nextBirthday", "2000-01-01")
                        .set("unbekannt", 1));

        assertThat(person.path("id").asString()).isNotEqualTo(foreignId);
        assertThat(person.path("age").isNull()).as("ohne Geburtstag kein age").isTrue();
        assertThat(person.path("nextBirthday").isNull())
                .as("ohne Geburtstag kein nextBirthday")
                .isTrue();
        assertThat(person.has("unbekannt")).isFalse();
        assertPersonSchema(person);
    }

    // ---------------------------------------------------------------- Tags (E12.3)

    @Test
    @DisplayName("Vertrag PersonCreate tagIds, Problem UNKNOWN_REFERENCE: Tag-ID, die es nicht gibt → 400 an"
            + " tagIds[0], kein Datensatz")
    void unknownTagId() {
        assertRejected(
                PersonBody.create("Max", "Bruder")
                        .set("tagIds", List.of(UUID.randomUUID().toString())),
                "tagIds[0]",
                "UNKNOWN_REFERENCE");
    }

    // ---------------------------------------------------------------- Zuweisung zu Anlässen (E3.3)

    @ParameterizedTest(name = "occasionIds {0}, Geburtstag {1}")
    @CsvSource({
        "fehlt, mit Jahr",
        "fehlt, ohne Jahr",
        "fehlt, null",
        "fehlt, fehlt",
        "null, mit Jahr",
        "null, ohne Jahr",
        "null, null",
        "null, fehlt"
    })
    @DisplayName("E3.6, Vertrag createPerson: occasionIds fehlt oder null → Vorbelegung: Weihnachten immer,"
            + " Geburtstag nur mit Geburtstag (auch ohne Jahr)")
    void missingOrNullOccasionIdsArePreset(String variant, String birthday) {
        PersonBody body = PersonBody.create("Max", "Bruder");
        body = variant.equals("fehlt") ? body.without("occasionIds") : body.occasionIds(null);
        switch (birthday) {
            case "mit Jahr" -> body.birthday(3, 4, 1990);
            case "ohne Jahr" -> body.birthday(3, 4, null);
            case "null" -> body.set("birthday", null);
            case "fehlt" -> body.without("birthday");
            default -> throw new IllegalArgumentException(birthday);
        }
        boolean withBirthday = birthday.endsWith("Jahr");

        String id = createPerson(anna, body).path("id").asString();

        List<String> expected =
                withBirthday ? List.of(birthdayId(anna), christmasId(anna)) : List.of(christmasId(anna));
        assertThat(strings(anna.get(PERSONS + "/" + id).json().path("occasionIds")))
                .containsExactlyInAnyOrderElementsOf(expected);
        assertThat(strings(occasion(anna, "CHRISTMAS").path("personIds"))).containsExactly(id);
        if (withBirthday) {
            assertThat(strings(occasion(anna, "BIRTHDAY").path("personIds"))).containsExactly(id);
        } else {
            assertEmptyList(occasion(anna, "BIRTHDAY").path("personIds"));
        }
    }

    @Test
    @DisplayName("E3.3, E3.6: occasionIds [] → keine Zuweisung, auch mit Geburtstag (keine Vorbelegung)")
    void emptyOccasionIdsMeansNone() {
        JsonNode person = createPerson(
                anna, PersonBody.create("Max", "Bruder").birthday(3, 4, 1990).occasionIds(List.of()));

        assertEmptyList(person.path("occasionIds"));
        assertEmptyList(occasion(anna, "BIRTHDAY").path("personIds"));
        assertEmptyList(occasion(anna, "CHRISTMAS").path("personIds"));
    }

    @Test
    @DisplayName("Vertrag createPerson BIRTHDAY_REQUIRED: Anlass Geburtstag ohne Geburtstag → 400 an Feld birthday")
    void birthdayOccasionWithoutBirthday() {
        assertFieldError(
                anna.post(
                        PERSONS,
                        PersonBody.create("Max", "Bruder")
                                .occasionIds(List.of(birthdayId(anna)))
                                .toMap()),
                "birthday",
                "BIRTHDAY_REQUIRED");
        assertThat(listPersons(anna)).as("kein Datensatz entstanden").isEmpty();
    }

    @Test
    @DisplayName("Vertrag Problem UNKNOWN_REFERENCE: unbekannte Anlass-ID → 400 an occasionIds[0]")
    void unknownOccasionId() {
        assertFieldError(
                anna.post(
                        PERSONS,
                        PersonBody.create("Max", "Bruder")
                                .occasionIds(List.of(UUID.randomUUID().toString()))
                                .toMap()),
                "occasionIds[0]",
                "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("E3.3: dieselbe Anlass-ID zweimal → DUPLICATE → 400 an occasionIds[1]")
    void duplicateOccasionId() {
        String christmas = christmasId(anna);
        assertFieldError(
                anna.post(
                        PERSONS,
                        PersonBody.create("Max", "Bruder")
                                .occasionIds(List.of(christmas, christmas))
                                .toMap()),
                "occasionIds[1]",
                "DUPLICATE");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED: null als Eintrag in occasionIds → 400 an occasionIds[0]")
    void nullOccasionIdEntry() {
        assertRejected(
                PersonBody.create("Max", "Bruder").occasionIds(Arrays.asList((String) null)),
                "occasionIds[0]",
                "MALFORMED");
    }

    @Test
    @DisplayName("E3.3: Geburtstag zweimal ohne Geburtsdatum → DUPLICATE an"
            + " occasionIds[1] und BIRTHDAY_REQUIRED an birthday")
    void birthdayOccasionTwiceWithoutBirthday() {
        String birthday = birthdayId(anna);
        int before = listPersons(anna).size();

        assertFieldErrors(
                anna.post(
                        PERSONS,
                        PersonBody.create("Max", "Bruder")
                                .occasionIds(List.of(birthday, birthday))
                                .toMap()),
                "occasionIds[1]:DUPLICATE",
                "birthday:BIRTHDAY_REQUIRED");
        assertThat(listPersons(anna)).as("kein Datensatz entstanden").hasSize(before);
    }

    // ---------------------------------------------------------------- Pflichtfelder und Längen (E1.1)

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"fehlt", "null", "nur Leerzeichen"})
    @DisplayName("E1.1: Name fehlt, ist null oder nur Leerzeichen → 400 REQUIRED, kein Datensatz")
    void nameRequired(String variant) {
        assertRejected(withVariant(PersonBody.create("x", "Bruder"), "name", variant), "name", "REQUIRED");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"fehlt", "null", "nur Leerzeichen"})
    @DisplayName("E1.1: Beziehung fehlt, ist null oder nur Leerzeichen → 400 REQUIRED, kein Datensatz")
    void relationRequired(String variant) {
        assertRejected(withVariant(PersonBody.create("Max", "x"), "relation", variant), "relation", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Problem: mehrere Fehler zugleich stehen alle in errors[], kein Datensatz")
    void severalErrorsAtOnce() {
        int before = listPersons(anna).size();

        assertFieldErrors(
                anna.post(
                        PERSONS,
                        PersonBody.create("  ", "")
                                .note("x".repeat(2001))
                                .birthday(0, 13, 1899)
                                .toMap()),
                "name:REQUIRED",
                "relation:REQUIRED",
                "note:TOO_LONG",
                "birthday.day:OUT_OF_RANGE",
                "birthday.month:OUT_OF_RANGE",
                "birthday.year:OUT_OF_RANGE");
        assertThat(listPersons(anna)).hasSize(before);
    }

    @Test
    @DisplayName("Vertrag Problem: birthday {} → je Feld nur der erste Fehler: drei REQUIRED, kein INVALID_DATE")
    void emptyBirthdayObject() {
        assertFieldErrors(
                anna.post(
                        PERSONS,
                        PersonBody.create("Max", "Bruder").birthday(Map.of()).toMap()),
                "birthday.day:REQUIRED",
                "birthday.month:REQUIRED",
                "birthday.year:REQUIRED");
    }

    @Test
    @DisplayName("Vertrag PersonCreate maxLength: Name 201 → TOO_LONG; 200 erlaubt")
    void nameLength() {
        assertRejected(PersonBody.create("n".repeat(201), "Bruder"), "name", "TOO_LONG");
        createPerson(anna, PersonBody.create("n".repeat(200), "Bruder"));
    }

    @Test
    @DisplayName("Vertrag PersonCreate maxLength: Länge zählt nach dem Trimmen"
            + " (200 Zeichen mit Leerzeichen am Rand erlaubt)")
    void nameLengthAfterTrimming() {
        JsonNode person = createPerson(anna, PersonBody.create("  " + "n".repeat(200) + "  ", "Bruder"));

        assertThat(person.path("name").asString()).isEqualTo("n".repeat(200));
    }

    @Test
    @DisplayName("Vertrag PersonCreate maxLength: Länge in Zeichen wie die Datenbank – 200 Emoji erlaubt, 201 TOO_LONG")
    void nameLengthCountsCharacters() {
        String emoji = "🎁"; // 🎁, in Java zwei char, für die Datenbank ein Zeichen

        JsonNode person = createPerson(anna, PersonBody.create(emoji.repeat(200), "Bruder"));
        assertThat(person.path("name").asString()).isEqualTo(emoji.repeat(200));

        assertRejected(PersonBody.create(emoji.repeat(201), "Bruder"), "name", "TOO_LONG");
    }

    @Test
    @DisplayName("Vertrag PersonCreate maxLength: Beziehung 101 → TOO_LONG; 100 erlaubt")
    void relationLength() {
        assertRejected(PersonBody.create("Max", "b".repeat(101)), "relation", "TOO_LONG");
        createPerson(anna, PersonBody.create("Max", "b".repeat(100)));
    }

    @Test
    @DisplayName("Vertrag PersonCreate maxLength: Notiz 2001 → TOO_LONG; 2000 erlaubt")
    void noteLength() {
        assertRejected(PersonBody.create("Max", "Bruder").note("x".repeat(2001)), "note", "TOO_LONG");
        createPerson(anna, PersonBody.create("Max", "Bruder").note("x".repeat(2000)));
    }

    @ParameterizedTest(name = "Feld {0}, Zeichen {1}")
    @CsvSource({
        "name, NUL",
        "name, LF",
        "name, CR",
        "name, TAB",
        "relation, NUL",
        "relation, LF",
        "relation, CR",
        "relation, TAB",
        "note, NUL"
    })
    @DisplayName("E1.1, QZ-06: Steuerzeichen in einem Textfeld → 400 MALFORMED, kein Datensatz (Zeilenumbruch und"
            + " Tabulator auch in Name und Beziehung)")
    void controlCharacterIsRejected(String field, String character) {
        String value = "vor" + controlCharacter(character) + "nach";

        assertRejected(PersonBody.create("Max", "Bruder").set(field, value), field, "MALFORMED");
    }

    @Test
    @DisplayName("E1.1: Zeilenumbruch (LF und CR LF) und Tabulator in der Notiz sind erlaubt")
    void lineBreakInNoteIsAllowed() {
        String note = "erste Zeile\n\tzweite Zeile\r\ndritte Zeile";

        JsonNode person = createPerson(anna, PersonBody.create("Max", "Bruder").note(note));

        assertThat(person.path("note").asString()).isEqualTo(note);
    }

    // ---------------------------------------------------------------- Geburtstag (Schema Birthday)

    @Test
    @DisplayName("Vertrag Birthday: Tag 0 → OUT_OF_RANGE an birthday.day")
    void dayZero() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(0, 4, 1990), "birthday.day", "OUT_OF_RANGE");
    }

    @Test
    @DisplayName("Vertrag Birthday: Tag 32 → OUT_OF_RANGE an birthday.day")
    void dayThirtyTwo() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(32, 4, 1990), "birthday.day", "OUT_OF_RANGE");
    }

    @Test
    @DisplayName("Vertrag Birthday: Monat 13 → OUT_OF_RANGE an birthday.month")
    void monthThirteen() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(1, 13, 1990), "birthday.month", "OUT_OF_RANGE");
    }

    @Test
    @DisplayName("Vertrag Birthday: Monat 0 → OUT_OF_RANGE an birthday.month")
    void monthZero() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(1, 0, 1990), "birthday.month", "OUT_OF_RANGE");
    }

    @Test
    @DisplayName("Vertrag Birthday: Monat fehlt → REQUIRED an birthday.month")
    void monthMissing() {
        assertRejected(
                PersonBody.create("Max", "Bruder").birthday(PersonBody.birthdayOf(1, null, 1990)),
                "birthday.month",
                "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Birthday (year Pflicht, null erlaubt): Schlüssel year fehlt → REQUIRED an birthday.year")
    void yearKeyMissing() {
        Map<String, Object> birthday = new LinkedHashMap<>();
        birthday.put("day", 1);
        birthday.put("month", 4);
        assertRejected(PersonBody.create("Max", "Bruder").birthday(birthday), "birthday.year", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Birthday: Tag fehlt → REQUIRED an birthday.day")
    void dayMissing() {
        assertRejected(
                PersonBody.create("Max", "Bruder").birthday(PersonBody.birthdayOf(null, 4, 1990)),
                "birthday.day",
                "REQUIRED");
    }

    @Test
    @DisplayName("E1.1: 31.02. → INVALID_DATE an birthday")
    void thirtyFirstOfFebruary() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(31, 2, null), "birthday", "INVALID_DATE");
    }

    @Test
    @DisplayName("E1.1: 29.02.2023 (kein Schaltjahr) → INVALID_DATE an birthday")
    void leapDayInCommonYear() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(29, 2, 2023), "birthday", "INVALID_DATE");
    }

    @Test
    @DisplayName("E1.1: 29.02.1900 (durch 100 teilbar, kein Schaltjahr) → INVALID_DATE")
    void leapDayIn1900() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(29, 2, 1900), "birthday", "INVALID_DATE");
    }

    @Test
    @DisplayName("E1.1, Vertrag Birthday: 29.02. ohne Jahr (year null) und mit Schaltjahr (2024) ist erlaubt")
    void leapDayAllowed() {
        JsonNode withoutYear =
                createPerson(anna, PersonBody.create("Ohne Jahr", "Freund").birthday(29, 2, null));
        createPerson(anna, PersonBody.create("Schaltjahr", "Freund").birthday(29, 2, 2024));

        assertThat(withoutYear.path("birthday").has("year"))
                .as("year vorhanden")
                .isTrue();
        assertThat(withoutYear.path("birthday").path("year").isNull())
                .as("year null")
                .isTrue();
    }

    @Test
    @DisplayName("Vertrag Birthday minimum 1900: Jahr 1899 → OUT_OF_RANGE an birthday.year; 1900 erlaubt")
    void yearMinimum() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(1, 1, 1899), "birthday.year", "OUT_OF_RANGE");
        createPerson(anna, PersonBody.create("Max", "Bruder").birthday(1, 1, 1900));
    }

    @Test
    @DisplayName("E1.1: Jahr 2027 (heute 21.11.2026) → DATE_IN_FUTURE an birthday.year")
    void yearInFuture() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(1, 1, 2027), "birthday.year", "DATE_IN_FUTURE");
    }

    @Test
    @DisplayName("E1.1: 24.12.2026 (heute 21.11.2026) → DATE_IN_FUTURE an birthday")
    void dateLaterThisYear() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(24, 12, 2026), "birthday", "DATE_IN_FUTURE");
    }

    @Test
    @DisplayName("Vertrag Birthday, Grenzwert: heute geboren (21.11.2026) ist erlaubt")
    void bornToday() {
        JsonNode person = createPerson(anna, PersonBody.create("Baby", "Nichte").birthday(21, 11, 2026));

        assertThat(person.path("birthday").path("year").asInt()).isEqualTo(2026);
        assertThat(person.path("nextBirthday").asString()).isEqualTo("2026-11-21");
    }

    @Test
    @DisplayName("E1.1, Grenzwert: morgen geboren (22.11.2026) → DATE_IN_FUTURE an birthday")
    void bornTomorrow() {
        assertRejected(PersonBody.create("Max", "Bruder").birthday(22, 11, 2026), "birthday", "DATE_IN_FUTURE");
    }

    @Test
    @DisplayName("QZ-17: 21.11. 23:30 UTC ist in Wien schon der 22.11. → am 22.11.2026 geboren ist erlaubt")
    void todayIsViennaDate() {
        clock.setInstant(Instant.parse("2026-11-21T23:30:00Z"));

        JsonNode person = createPerson(anna, PersonBody.create("Baby", "Nichte").birthday(22, 11, 2026));

        assertThat(person.path("nextBirthday").asString()).isEqualTo("2026-11-22");
    }

    // ---------------------------------------------------------------- Body nicht lesbar, falscher Typ

    @ParameterizedTest(name = "Body {0}")
    @ValueSource(strings = {"[]", "\"text\"", "null"})
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: Body ist kein Objekt → 400, kein Datensatz")
    void bodyIsNoObject(String body) {
        assertProblem(anna.raw("POST", PERSONS, "application/json", body), 400, "MALFORMED_REQUEST");
        assertThat(listPersons(anna)).isEmpty();
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: Body über 64 KB (Notiz mit 70 000 Zeichen) → 400, nicht"
            + " VALIDATION_FAILED, kein Datensatz")
    void bodyTooLarge() {
        assertProblem(
                anna.post(
                        PERSONS,
                        PersonBody.create("Max", "Bruder")
                                .note("x".repeat(70_000))
                                .toMap()),
                400,
                "MALFORMED_REQUEST");
        assertThat(listPersons(anna)).isEmpty();
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            {"name": 123, "relation": "Bruder"}                                                   | name
            {"name": "Max", "relation": "Bruder", "birthday": {"day": "3", "month": 4, "year": 1990}} | birthday.day
            {"name": "Max", "relation": "Bruder", "birthday": "3.4."}                             | birthday
            {"name": "Max", "relation": "Bruder", "occasionIds": ["abc"]}                         | occasionIds[0]
            """)
    @DisplayName("Vertrag Problem MALFORMED: falscher Typ eines Feldes → 400 mit Feldpfad, kein Datensatz")
    void wrongTypeHasFieldPath(String body, String field) {
        assertFieldError(anna.post(PERSONS, body), field, "MALFORMED");
        assertThat(listPersons(anna)).isEmpty();
    }

    // ---------------------------------------------------------------- Anmeldung

    @Test
    @DisplayName("R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED")
    void withoutLogin() {
        ApiClient guest = new ApiClient(port);
        guest.fetchCsrf();

        assertProblem(guest.post(PERSONS, PersonBody.create("Max", "Bruder").toMap()), 401, "NOT_AUTHENTICATED");
    }

    @Test
    @DisplayName("QZ-09, Vertrag Problem CSRF_INVALID: anlegen ohne Token → 403, kein Datensatz")
    void withoutCsrfToken() {
        anna.useNoCsrfToken();

        assertProblem(anna.post(PERSONS, PersonBody.create("Max", "Bruder").toMap()), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(listPersons(anna)).isEmpty();
    }

    // ---------------------------------------------------------------- Hilfen

    /** Pflichtfeld je Fall: Schlüssel fehlt, Wert {@code null} oder nur Leerzeichen. */
    private static PersonBody withVariant(PersonBody body, String field, String variant) {
        return switch (variant) {
            case "fehlt" -> body.without(field);
            case "null" -> body.set(field, null);
            case "nur Leerzeichen" -> body.set(field, "   ");
            default -> throw new IllegalArgumentException(variant);
        };
    }

    /** Steuerzeichen nach Kurzname: Nullzeichen, Zeilenumbruch (LF), Wagenrücklauf (CR), Tabulator. */
    private static String controlCharacter(String name) {
        return switch (name) {
            case "NUL" -> "\u0000";
            case "LF" -> "\n";
            case "CR" -> "\r";
            case "TAB" -> "\t";
            default -> throw new IllegalArgumentException(name);
        };
    }

    /** Erwartet genau diesen Feldfehler und prüft, dass keine Person entstanden ist (E1.1). */
    private void assertRejected(PersonBody body, String field, String code) {
        int before = listPersons(anna).size();
        assertFieldError(anna.post(PERSONS, body.toMap()), field, code);
        assertThat(listPersons(anna)).as("kein Datensatz entstanden").hasSize(before);
    }
}
