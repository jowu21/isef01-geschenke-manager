// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * QZ-08 für Personen: Konto B ruft IDs von Konto A direkt auf und versucht sie zu ändern; kein fremder
 * Inhalt wird ausgeliefert oder verändert (R.4: jedes Konto sieht nur seine eigenen Daten). Fremde IDs verhalten sich
 * wie nicht vorhandene ({@code openapi.yaml}: 404 „nicht vorhanden oder fremdes Konto“).
 */
@IntegrationTest
@DisplayName("Personen: Datentrennung zwischen zwei Konten (QZ-08)")
class PersonDataSeparationTest extends PersonApiTestBase {

    String annasPerson;

    JsonNode annasPersonBefore;

    @BeforeEach
    void annaHasAPerson() {
        annasPerson = createPerson(
                        anna,
                        PersonBody.create("Annas Mutter", "Mutter")
                                .birthday(3, 4, 1960)
                                .note("privat")
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();
        annasPersonBefore = anna.get(PERSONS + "/" + annasPerson).json();
    }

    @Test
    @DisplayName("QZ-08: GET /persons zeigt nur die eigenen Personen")
    void listShowsOnlyOwnPersons() {
        createPerson(bert, "Berts Vater", "Vater");

        assertThat(listPersons(bert)).extracting(p -> p.path("name").asString()).containsExactly("Berts Vater");
        assertThat(listPersons(anna)).extracting(p -> p.path("name").asString()).containsExactly("Annas Mutter");
    }

    @Test
    @DisplayName("QZ-08: fremde Person lesen → 404 NOT_FOUND, kein Inhalt")
    void readForeignPerson() {
        assertProblem(bert.get(PERSONS + "/" + annasPerson), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("QZ-08: fremde Person ändern → 404 NOT_FOUND, bei Konto A unverändert")
    void updateForeignPerson() {
        assertProblem(
                bert.put(
                        PERSONS + "/" + annasPerson,
                        PersonBody.update("Übernommen", "Fremd").toMap()),
                404,
                "NOT_FOUND");

        assertThat(anna.get(PERSONS + "/" + annasPerson).json()).isEqualTo(annasPersonBefore);
    }

    @Test
    @DisplayName("QZ-08: fremde Person mit ungültigem Body ändern → 404 NOT_FOUND, nicht 400 (404 vor 400)")
    void updateForeignPersonWithInvalidBody() {
        assertProblem(
                bert.put(PERSONS + "/" + annasPerson, PersonBody.update("", "").toMap()), 404, "NOT_FOUND");

        assertThat(anna.get(PERSONS + "/" + annasPerson).json()).isEqualTo(annasPersonBefore);
    }

    @Test
    @DisplayName("QZ-08: fremde Person löschen → 404 NOT_FOUND, bei Konto A noch vorhanden")
    void deleteForeignPerson() {
        assertProblem(bert.delete(PERSONS + "/" + annasPerson), 404, "NOT_FOUND");

        assertThat(anna.get(PERSONS + "/" + annasPerson).json()).isEqualTo(annasPersonBefore);
    }

    @Test
    @DisplayName("QZ-08: fremde Anlass-ID beim Anlegen → 400 UNKNOWN_REFERENCE an occasionIds[0]")
    void foreignOccasionOnCreate() {
        assertFieldError(
                bert.post(
                        PERSONS,
                        PersonBody.create("Bert-Person", "Freund")
                                .occasionIds(List.of(christmasId(anna)))
                                .toMap()),
                "occasionIds[0]",
                "UNKNOWN_REFERENCE");
        assertThat(listPersons(bert)).as("keine Person bei Konto B entstanden").isEmpty();
        assertThat(strings(occasion(anna, "CHRISTMAS").path("personIds"))).containsExactly(annasPerson);
    }

    @Test
    @DisplayName("QZ-08: fremde Anlass-ID beim Ändern → 400 UNKNOWN_REFERENCE an occasionIds[0]")
    void foreignOccasionOnUpdate() {
        String bertsPerson = createPerson(bert, "Berts Vater", "Vater");

        assertFieldError(
                bert.put(
                        PERSONS + "/" + bertsPerson,
                        PersonBody.update("Berts Vater", "Vater")
                                .occasionIds(List.of(christmasId(anna)))
                                .toMap()),
                "occasionIds[0]",
                "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("QZ-08: fremde Personen erscheinen nicht in den eigenen Anlässen")
    void foreignPersonsNotInOccasions() {
        assertEmptyList(occasion(bert, "BIRTHDAY").path("personIds"));
        assertEmptyList(occasion(bert, "CHRISTMAS").path("personIds"));
    }
}
