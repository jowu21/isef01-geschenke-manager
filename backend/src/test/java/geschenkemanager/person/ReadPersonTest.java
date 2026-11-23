// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Personen: {@code GET /persons} (sortiert nach Name) und {@code GET /persons/{id}}
 * nach {@code openapi.yaml} (E1: Personenliste mit Geburtstag und weiteren Angaben; E5.1 Grundlage).
 */
@IntegrationTest
@DisplayName("Personen: lesen")
class ReadPersonTest extends PersonApiTestBase {

    @Test
    @DisplayName("Vertrag listPersons: leere Liste als { items: [] }")
    void emptyList() {
        JsonNode body = anna.get(PERSONS).json();

        assertThat(body.path("items").isArray()).isTrue();
        assertEmptyList(body.path("items"));
    }

    @Test
    @DisplayName("E1: sortiert nach Name ohne Groß-/Kleinschreibung, Ä wie A")
    void sortedByNameGerman() {
        for (String name : new String[] {"bert", "Zoe", "Ärzte-Onkel", "Anna", "anton"}) {
            createPerson(anna, name, "Freund");
        }

        assertThat(listPersons(anna))
                .extracting(p -> p.path("name").asString())
                .containsExactly("Anna", "anton", "Ärzte-Onkel", "bert", "Zoe");
    }

    @Test
    @DisplayName("E1: ß wie ss (Maß vor Masse vor Mast)")
    void sharpSSortsLikeDoubleS() {
        for (String name : new String[] {"Mast", "Masse", "Maß"}) {
            createPerson(anna, name, "Freund");
        }

        assertThat(listPersons(anna))
                .extracting(p -> p.path("name").asString())
                .containsExactly("Maß", "Masse", "Mast");
    }

    @Test
    @DisplayName("E1: gleiche Namen und Namen, die sich nur in Groß-/Kleinschreibung"
            + " unterscheiden, stehen alle an ihrer Stelle in der Liste")
    void equalNamesAreAllListed() {
        for (String name : new String[] {"Zoe", "eva", "Eva", "Eva", "Bert"}) {
            createPerson(anna, name, "Freund");
        }

        List<String> names =
                listPersons(anna).stream().map(p -> p.path("name").asString()).toList();
        assertThat(names).hasSize(5);
        assertThat(names.getFirst()).isEqualTo("Bert");
        assertThat(names.subList(1, 4)).containsExactlyInAnyOrder("eva", "Eva", "Eva");
        assertThat(names.getLast()).isEqualTo("Zoe");
    }

    @Test
    @DisplayName("Vertrag Person: jede Person in der Liste hat die Form des Schemas")
    void listItemsMatchSchema() {
        createPerson(
                anna,
                PersonBody.create("Mit Geburtstag", "Freund")
                        .birthday(3, 4, 1990)
                        .note("Notiz"));
        createPerson(anna, PersonBody.create("Ohne Jahr", "Freund").birthday(24, 12, null));
        createPerson(anna, "Ohne Geburtstag", "Freund");

        List<JsonNode> persons = listPersons(anna);

        assertThat(persons).hasSize(3);
        persons.forEach(PersonApiTestBase::assertPersonSchema);
    }

    @Test
    @DisplayName("Vertrag getPerson: eine Person → 200, gleich wie in der Liste")
    void getSinglePerson() {
        String id = createPerson(anna, "Max", "Bruder");

        JsonNode single = anna.get(PERSONS + "/" + id).json();

        assertThat(single.path("id").asString()).isEqualTo(id);
        assertPersonSchema(single);
        assertThat(listPersons(anna)).containsExactly(single);
    }

    @Test
    @DisplayName("Vertrag getPerson NOT_FOUND: unbekannte ID → 404")
    void unknownId() {
        assertProblem(anna.get(PERSONS + "/" + UUID.randomUUID()), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Vertrag getPerson NOT_FOUND: keine gültige UUID im Pfad → 404 NOT_FOUND")
    void malformedId() {
        assertProblem(anna.get(PERSONS + "/keine-uuid"), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED")
    void withoutLogin() {
        assertProblem(new ApiClient(port).get(PERSONS), 401, "NOT_AUTHENTICATED");
    }
}
