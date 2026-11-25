// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import geschenkemanager.testsupport.PersonBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Steuerzeichen in Textfeldern (Regel Backend): Sie werden vor dem Trimmen geprüft. Ein Steuerzeichen am Anfang oder
 * Ende (z. B. U+001F, das Java beim Trimmen als Leerraum entfernen würde) ist deshalb ebenso {@code MALFORMED} wie eines
 * in der Mitte. Zeilenumbruch und Tabulator sind nur in mehrzeiligen Feldern erlaubt (Notiz einer Person, Beschreibung
 * eines Eintrags); dort werden sie am Rand wie Leerzeichen getrimmt.
 */
@IntegrationTest
@DisplayName("Textfelder: Steuerzeichen am Rand und in der Mitte")
class ControlCharacterTest extends GiftApiTestBase {

    /** Steuerzeichen, das {@code String.strip()} als Leerraum ansieht (Unit Separator). */
    private static final String US = "\u001F";

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "person.name, Anfang",
        "person.name, Ende",
        "person.name, Mitte",
        "person.relation, Anfang",
        "person.relation, Ende",
        "person.note, Anfang",
        "person.note, Ende",
        "person.note, Mitte",
        "occasion.name, Anfang",
        "occasion.name, Ende",
        "occasion.name, Mitte",
        "gift.title, Anfang",
        "gift.title, Ende",
        "gift.title, Mitte",
        "gift.description, Anfang",
        "gift.description, Ende",
        "gift.description, Mitte",
        "gift.url, Anfang",
        "gift.url, Ende",
        "task.text, Anfang",
        "task.text, Ende",
        "task.text, Mitte"
    })
    @DisplayName("Regel Backend: Steuerzeichen U+001F am Anfang, am Ende oder in der Mitte → 400 MALFORMED am Feld,"
            + " nichts angelegt")
    void unitSeparatorIsRejected(String field, String position) {
        String value = switch (position) {
            case "Anfang" -> US + base(field);
            case "Ende" -> base(field) + US;
            case "Mitte" -> base(field).substring(0, 2) + US + base(field).substring(2);
            default -> throw new IllegalArgumentException(position);
        };

        Fixture fixture = prepare(field);
        assertFieldError(send(field, value, fixture), fieldName(field), "MALFORMED");
        assertNothingCreated(field, fixture);
    }

    @ParameterizedTest(name = "{0} mit {1} am Rand")
    @CsvSource({
        "person.name, TAB",
        "person.name, LF",
        "person.relation, TAB",
        "occasion.name, TAB",
        "occasion.name, LF",
        "gift.title, TAB",
        "gift.title, LF",
        "gift.url, LF",
        "task.text, TAB",
        "task.text, CR"
    })
    @DisplayName("Regel Backend: Tabulator oder Zeilenumbruch am Rand eines einzeiligen Feldes → 400 MALFORMED (nicht"
            + " getrimmt)")
    void lineBreakOrTabAtEdgeOfSingleLineField(String field, String character) {
        String value = base(field) + controlCharacter(character);

        Fixture fixture = prepare(field);
        assertFieldError(send(field, value, fixture), fieldName(field), "MALFORMED");
        assertNothingCreated(field, fixture);
    }

    @ParameterizedTest(name = "{0} mit {1} am Rand")
    @CsvSource({"person.note, TAB", "person.note, LF", "gift.description, TAB", "gift.description, CR"})
    @DisplayName("Regel Backend: Notiz und Beschreibung dürfen Tabulator und Zeilenumbruch enthalten; am Rand werden"
            + " sie getrimmt")
    void lineBreakOrTabAtEdgeOfMultilineFieldIsTrimmed(String field, String character) {
        String c = controlCharacter(character);
        String value = c + "erste Zeile\nzweite Zeile" + c;

        ApiResponse response = send(field, value, prepare(field));

        assertThat(response.status()).as("%s", response).isEqualTo(201);
        assertThat(response.json().path(fieldName(field)).asString()).isEqualTo("erste Zeile\nzweite Zeile");
    }

    @Test
    @DisplayName("Regel Backend: Steuerzeichen am Rand des Benutzernamens → 400 MALFORMED an username")
    void unitSeparatorAtEdgeOfUsername() {
        ApiClient guest = new ApiClient(port);

        assertFieldError(guest.login(US + "emil", "x"), "username", "MALFORMED");
        assertFieldError(guest.login("emil" + US, "x"), "username", "MALFORMED");
    }

    // ---------------------------------------------------------------- Hilfen

    /** Was ein Fall vorher braucht: eine Person (für Einträge) und eine Idee (für Aufgaben). */
    private record Fixture(String personId, JsonNode idea) {}

    private Fixture prepare(String field) {
        if (field.startsWith("gift.") || field.startsWith("task.")) {
            String person = personWithoutBirthday(anna, "Max");
            JsonNode idea = field.startsWith("task.") ? createIdea(anna, person, "Buch") : null;
            return new Fixture(person, idea);
        }
        return new Fixture(null, null);
    }

    private ApiResponse send(String field, String value, Fixture fixture) {
        return switch (field) {
            case "person.name" ->
                anna.post(PERSONS, PersonBody.create(value, "Freund").toMap());
            case "person.relation" ->
                anna.post(PERSONS, PersonBody.create("Max", value).toMap());
            case "person.note" ->
                anna.post(
                        PERSONS, PersonBody.create("Max", "Freund").note(value).toMap());
            case "occasion.name" ->
                anna.post(
                        OCCASIONS, OccasionBody.of(value, "2026-12-18", "ONCE").toMap());
            case "gift.title" ->
                anna.post(GIFTS, GiftBody.create(fixture.personId(), value).toMap());
            case "gift.description" ->
                anna.post(
                        GIFTS,
                        GiftBody.create(fixture.personId(), "Buch")
                                .description(value)
                                .toMap());
            case "gift.url" ->
                anna.post(
                        GIFTS,
                        GiftBody.create(fixture.personId(), "Buch").url(value).toMap());
            case "task.text" -> addTask(anna, id(fixture.idea()), value);
            default -> throw new IllegalArgumentException(field);
        };
    }

    /** Prüft, dass der abgelehnte Aufruf nichts angelegt hat. */
    private void assertNothingCreated(String field, Fixture fixture) {
        switch (field.substring(0, field.indexOf('.'))) {
            case "person" -> assertThat(listPersons(anna)).isEmpty();
            case "occasion" -> assertThat(customOccasions(anna)).isEmpty();
            case "gift" -> assertThat(listGifts(anna)).isEmpty();
            case "task" -> assertThat(getGift(anna, id(fixture.idea()))).isEqualTo(fixture.idea());
            default -> throw new IllegalArgumentException(field);
        }
    }

    /** Gültiger Wert ohne Steuerzeichen, mindestens drei Zeichen lang. */
    private static String base(String field) {
        return field.equals("gift.url") ? "https://example.org/buch" : "Wert";
    }

    /** Name des Feldes im Body und in {@code errors[]}, z. B. {@code title}. */
    private static String fieldName(String field) {
        return field.substring(field.indexOf('.') + 1);
    }

    private static String controlCharacter(String name) {
        return switch (name) {
            case "TAB" -> "\t";
            case "LF" -> "\n";
            case "CR" -> "\r";
            default -> throw new IllegalArgumentException(name);
        };
    }
}
