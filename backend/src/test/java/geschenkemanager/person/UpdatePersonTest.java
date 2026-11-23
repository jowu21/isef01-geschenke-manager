// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Personen: {@code PUT /persons/{id}} nach {@code openapi.yaml} (E1.1 bearbeiten;
 * E3.3 Zuweisungen setzen und abwählen). Bei {@code PUT} werden alle Felder mitgeschickt; ein fehlendes Feld ist ein
 * Eingabefehler, damit nichts versehentlich geleert wird (Vertrag: „leeren nur mit null bzw. []“).
 */
@IntegrationTest
@DisplayName("Personen: ändern")
class UpdatePersonTest extends PersonApiTestBase {

    @Test
    @DisplayName("E1.1: alle Felder ändern → 200, beim erneuten Laden gleich")
    void updateAllFields() {
        String id = createPerson(anna, "Max", "Bruder");

        ApiResponse response = anna.put(
                PERSONS + "/" + id,
                PersonBody.update("Maximilian", "Cousin")
                        .birthday(3, 4, 1990)
                        .note("liest gern")
                        .occasionIds(List.of(birthdayId(anna)))
                        .toMap());

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        JsonNode reloaded = anna.get(PERSONS + "/" + id).json();
        assertThat(reloaded).isEqualTo(response.json());
        assertThat(reloaded.path("name").asString()).isEqualTo("Maximilian");
        assertThat(reloaded.path("relation").asString()).isEqualTo("Cousin");
        assertThat(reloaded.path("birthday").path("year").asInt()).isEqualTo(1990);
        assertThat(reloaded.path("note").asString()).isEqualTo("liest gern");
        assertThat(strings(reloaded.path("occasionIds"))).containsExactly(birthdayId(anna));
        assertPersonSchema(reloaded);
    }

    @Test
    @DisplayName("E3.3: occasionIds ersetzt die Zuweisungen; [] wählt alle ab")
    void occasionIdsReplaceAssignments() {
        String id = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();

        JsonNode person = anna.put(
                        PERSONS + "/" + id,
                        PersonBody.update("Max", "Bruder").birthday(3, 4, 1990).toMap())
                .json();

        assertEmptyList(person.path("occasionIds"));
        assertEmptyList(occasion(anna, "BIRTHDAY").path("personIds"));
        assertEmptyList(occasion(anna, "CHRISTMAS").path("personIds"));
    }

    @Test
    @DisplayName("E3.3: von [Geburtstag, Weihnachten] auf [Weihnachten] – Geburtstag abgewählt, Weihnachten bleibt")
    void deselectBirthdayOnly() {
        String id = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();

        JsonNode person = anna.put(
                        PERSONS + "/" + id,
                        PersonBody.update("Max", "Bruder")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(christmasId(anna)))
                                .toMap())
                .json();

        assertThat(strings(person.path("occasionIds"))).containsExactly(christmasId(anna));
        assertEmptyList(occasion(anna, "BIRTHDAY").path("personIds"));
        assertThat(strings(occasion(anna, "CHRISTMAS").path("personIds"))).containsExactly(id);
    }

    @Test
    @DisplayName("E1.1, E3.3: Geburtstag entfernen und zugleich den Anlass Geburtstag abwählen → 200")
    void removeBirthdayAndDeselectOccasion() {
        String id = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();

        ApiResponse response = anna.put(
                PERSONS + "/" + id,
                PersonBody.update("Max", "Bruder")
                        .occasionIds(List.of(christmasId(anna)))
                        .toMap());

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertThat(response.json().path("birthday").isNull()).isTrue();
        assertThat(response.json().path("nextBirthday").isNull()).isTrue();
        assertEmptyList(occasion(anna, "BIRTHDAY").path("personIds"));
    }

    @Test
    @DisplayName("E1.1: Geburtstag und Notiz mit null leeren (ohne Zuweisung zum Geburtstag)")
    void clearBirthdayAndNote() {
        String id = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder").birthday(3, 4, 1990).note("alt"))
                .path("id")
                .asString();

        JsonNode person = anna.put(
                        PERSONS + "/" + id, PersonBody.update("Max", "Bruder").toMap())
                .json();

        assertThat(person.path("birthday").isNull()).isTrue();
        assertThat(person.path("note").isNull()).isTrue();
        assertPersonSchema(person);
    }

    @Test
    @DisplayName("Vertrag updatePerson BIRTHDAY_REQUIRED: Geburtstag entfernen, aber Anlass Geburtstag behalten → 400")
    void removeBirthdayButKeepOccasion() {
        String id = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder").birthday(3, 4, 1990).occasionIds(List.of(birthdayId(anna))))
                .path("id")
                .asString();
        JsonNode before = anna.get(PERSONS + "/" + id).json();

        assertFieldError(
                anna.put(
                        PERSONS + "/" + id,
                        PersonBody.update("Max", "Bruder")
                                .occasionIds(List.of(birthdayId(anna)))
                                .toMap()),
                "birthday",
                "BIRTHDAY_REQUIRED");
        assertThat(anna.get(PERSONS + "/" + id).json()).as("unverändert").isEqualTo(before);
    }

    @ParameterizedTest(name = "Feld {0} fehlt")
    @ValueSource(strings = {"name", "relation", "birthday", "note", "occasionIds", "tagIds"})
    @DisplayName("Vertrag PersonUpdate (alle Felder Pflicht): fehlender Schlüssel → 400 REQUIRED, Person unverändert")
    void missingKeyIsRequired(String field) {
        String id = createPerson(anna, "Max", "Bruder");
        JsonNode before = anna.get(PERSONS + "/" + id).json();

        assertFieldError(
                anna.put(
                        PERSONS + "/" + id,
                        PersonBody.update("Max", "Bruder").without(field).toMap()),
                field,
                "REQUIRED");
        assertThat(anna.get(PERSONS + "/" + id).json()).as("unverändert").isEqualTo(before);
    }

    @ParameterizedTest(name = "{0} null")
    @ValueSource(strings = {"occasionIds", "tagIds"})
    @DisplayName("Vertrag PersonUpdate: Liste null statt [] beim Ändern → 400 REQUIRED")
    void nullListIsRequired(String field) {
        String id = createPerson(anna, "Max", "Bruder");

        assertFieldError(
                anna.put(
                        PERSONS + "/" + id,
                        PersonBody.update("Max", "Bruder").set(field, null).toMap()),
                field,
                "REQUIRED");
    }

    @ParameterizedTest(name = "tagIds [{0}] → {1}")
    @CsvSource({"unbekannte ID, UNKNOWN_REFERENCE", "null, MALFORMED"})
    @DisplayName("Vertrag PersonUpdate tagIds: Tag-ID, die es nicht gibt, oder null als Eintrag → 400 an tagIds[0],"
            + " Person unverändert")
    void invalidTagIdOnUpdate(String entry, String code) {
        String id = createPerson(anna, "Max", "Bruder");
        JsonNode before = anna.get(PERSONS + "/" + id).json();
        String tagId = entry.equals("null") ? null : UUID.randomUUID().toString();

        assertFieldError(
                anna.put(
                        PERSONS + "/" + id,
                        PersonBody.update("Max", "Bruder")
                                .set("tagIds", Arrays.asList(tagId))
                                .toMap()),
                "tagIds[0]",
                code);
        assertThat(anna.get(PERSONS + "/" + id).json()).as("unverändert").isEqualTo(before);
    }

    @Test
    @DisplayName("E1.1 beim Ändern: Name leer → 400 REQUIRED, Person unverändert")
    void emptyNameOnUpdate() {
        String id = createPerson(anna, "Max", "Bruder");
        JsonNode before = anna.get(PERSONS + "/" + id).json();

        assertFieldError(
                anna.put(PERSONS + "/" + id, PersonBody.update("", "Bruder").toMap()), "name", "REQUIRED");
        assertThat(anna.get(PERSONS + "/" + id).json()).isEqualTo(before);
    }

    @Test
    @DisplayName("R.4: ändern ohne Anmeldung (mit gültigem Token) → 401, Person unverändert")
    void withoutLogin() {
        String id = createPerson(anna, "Max", "Bruder");
        ApiClient guest = new ApiClient(port);
        guest.fetchCsrf();

        assertProblem(
                guest.put(PERSONS + "/" + id, PersonBody.update("Neu", "Bruder").toMap()), 401, "NOT_AUTHENTICATED");
        assertThat(anna.get(PERSONS + "/" + id).json().path("name").asString()).isEqualTo("Max");
    }

    @Test
    @DisplayName("Vertrag updatePerson NOT_FOUND: unbekannte ID → 404, auch mit ungültigem Body (404 vor 400)")
    void unknownId() {
        assertProblem(
                anna.put(
                        PERSONS + "/" + UUID.randomUUID(),
                        PersonBody.update("", "Bruder").toMap()),
                404,
                "NOT_FOUND");
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: ändern ohne Token → 403, Person unverändert")
    void withoutCsrfToken() {
        String id = createPerson(anna, "Max", "Bruder");
        anna.useNoCsrfToken();

        assertProblem(
                anna.put(PERSONS + "/" + id, PersonBody.update("Neu", "Bruder").toMap()), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(anna.get(PERSONS + "/" + id).json().path("name").asString()).isEqualTo("Max");
    }
}
