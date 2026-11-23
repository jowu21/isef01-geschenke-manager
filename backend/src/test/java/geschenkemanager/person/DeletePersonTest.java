// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Personen: {@code DELETE /persons/{id}} (E1.2: Löschen entfernt alle zugehörigen
 * Daten, keine verwaisten Datensätze; QZ-06). Bis es Geschenke gibt, betrifft das die Person und ihre Zuweisungen zu
 * Anlässen.
 */
@IntegrationTest
@DisplayName("Personen: löschen")
class DeletePersonTest extends PersonApiTestBase {

    @Test
    @DisplayName("E1.2, QZ-06: Zuweisungen zu Geburtstag und Weihnachten verschwinden mit der Person")
    void deleteRemovesAssignments() {
        String id = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();

        assertThat(anna.delete(PERSONS + "/" + id).status()).isEqualTo(204);

        assertEmptyList(occasion(anna, "BIRTHDAY").path("personIds"));
        assertEmptyList(occasion(anna, "CHRISTMAS").path("personIds"));
    }

    @Test
    @DisplayName("E1.2: andere Personen bleiben unverändert")
    void otherPersonsStay() {
        String keep = createPerson(
                        anna, PersonBody.create("Bleibt", "Schwester").occasionIds(List.of(christmasId(anna))))
                .path("id")
                .asString();
        String delete = createPerson(anna, PersonBody.create("Geht", "Bruder").occasionIds(List.of(christmasId(anna))))
                .path("id")
                .asString();

        assertThat(anna.delete(PERSONS + "/" + delete).status()).isEqualTo(204);

        assertThat(listPersons(anna)).extracting(p -> p.path("id").asString()).containsExactly(keep);
        assertThat(strings(occasion(anna, "CHRISTMAS").path("personIds"))).containsExactly(keep);
    }

    @Test
    @DisplayName("E1.2, Vertrag deletePerson: 204 ohne Body, danach GET 404, nicht mehr in der Liste; zweites Löschen"
            + " (ID nicht mehr vorhanden) → 404 NOT_FOUND")
    void deleteTwice() {
        String id = createPerson(anna, "Max", "Bruder");

        ApiResponse response = anna.delete(PERSONS + "/" + id);

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        assertProblem(anna.get(PERSONS + "/" + id), 404, "NOT_FOUND");
        assertThat(listPersons(anna)).isEmpty();
        assertProblem(anna.delete(PERSONS + "/" + id), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("R.4: löschen ohne Anmeldung (mit gültigem Token) → 401, Person bleibt")
    void withoutLogin() {
        String id = createPerson(anna, "Max", "Bruder");
        ApiClient guest = new ApiClient(port);
        guest.fetchCsrf();

        assertProblem(guest.delete(PERSONS + "/" + id), 401, "NOT_AUTHENTICATED");
        assertThat(anna.get(PERSONS + "/" + id).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: löschen ohne Token → 403, Person bleibt")
    void withoutCsrfToken() {
        String id = createPerson(anna, "Max", "Bruder");
        anna.useNoCsrfToken();

        assertProblem(anna.delete(PERSONS + "/" + id), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(anna.get(PERSONS + "/" + id).status()).isEqualTo(200);
    }
}
