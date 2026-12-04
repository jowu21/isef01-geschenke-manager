// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

/**
 * Grundlage der Tests für Personen und Anlässe: zwei angemeldete Konten {@link #anna} und {@link #bert} (für die
 * Datentrennung, QZ-08) und vor jedem Test leere Personenlisten (damit auch keine Geschenke) und keine eigenen
 * Anlässe in beiden Konten. Aufgeräumt wird nur über die API, wie ein Benutzer es täte.
 */
public abstract class PersonApiTestBase extends ApiTestBase {

    public static final String PERSONS = ApiClient.API + "/persons";

    public static final String OCCASIONS = ApiClient.API + "/occasions";

    public static final String TAGS = ApiClient.API + "/tags";

    /** Angemeldet als {@link TestAccounts#ANNA}; derselbe Client wie {@link #api}. */
    protected ApiClient anna;

    /** Angemeldet als {@link TestAccounts#BERT}. */
    protected ApiClient bert;

    @BeforeEach
    void loginAndClean() {
        anna = api;
        bert = new ApiClient(port);
        assertThat(anna.login(TestAccounts.ANNA).status()).as("Anmeldung anna").isEqualTo(200);
        assertThat(bert.login(TestAccounts.BERT).status()).as("Anmeldung bert").isEqualTo(200);
        deleteAllPersons(anna);
        deleteAllPersons(bert);
        deleteCustomOccasions(anna);
        deleteCustomOccasions(bert);
    }

    // ---------------------------------------------------------------- Personen

    /** Legt eine Person an und gibt die Antwort als JSON zurück; erwartet 201. */
    protected static JsonNode createPerson(ApiClient client, PersonBody body) {
        ApiResponse response = client.post(PERSONS, body.toMap());
        assertThat(response.status()).as("Person anlegen: %s", response).isEqualTo(201);
        return response.json();
    }

    /** Legt eine Person nur mit Name und Beziehung an und gibt ihre ID zurück. */
    protected static String createPerson(ApiClient client, String name, String relation) {
        return createPerson(client, PersonBody.create(name, relation))
                .path("id")
                .asString();
    }

    /** {@code GET /persons} als Liste der {@code items}. */
    protected static List<JsonNode> listPersons(ApiClient client) {
        ApiResponse response = client.get(PERSONS);
        assertThat(response.status()).as("Personen lesen: %s", response).isEqualTo(200);
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        return items;
    }

    protected static void deleteAllPersons(ApiClient client) {
        for (JsonNode person : listPersons(client)) {
            ApiResponse response =
                    client.delete(PERSONS + "/" + person.path("id").asString());
            assertThat(response.status()).as("Aufräumen: %s", response).isEqualTo(204);
        }
    }

    /**
     * Prüft die Form einer Person nach Schema {@code Person} in {@code openapi.yaml}: Pflichtfelder vorhanden, mit
     * passendem Typ; {@code nextBirthday} ist ein Datum oder {@code null}, {@code age} eine Ganzzahl oder {@code null}.
     */
    protected static void assertPersonSchema(JsonNode person) {
        assertThat(person.path("id").isString()).as("id in %s", person).isTrue();
        assertThat(UUID.fromString(person.path("id").asString())).isNotNull();
        assertThat(person.path("name").isString()).as("name in %s", person).isTrue();
        assertThat(person.path("relation").isString())
                .as("relation in %s", person)
                .isTrue();
        assertThat(person.has("birthday"))
                .as("birthday vorhanden in %s", person)
                .isTrue();
        assertThat(person.path("birthday").isNull() || person.path("birthday").isObject())
                .as("birthday Objekt oder null in %s", person)
                .isTrue();
        assertThat(person.has("note")).as("note vorhanden in %s", person).isTrue();
        assertThat(person.path("note").isNull() || person.path("note").isString())
                .as("note Text oder null in %s", person)
                .isTrue();
        assertThat(person.path("occasionIds").isArray())
                .as("occasionIds Liste in %s", person)
                .isTrue();
        assertThat(person.has("nextBirthday"))
                .as("nextBirthday vorhanden in %s", person)
                .isTrue();
        assertThat(person.path("nextBirthday").isNull()
                        || person.path("nextBirthday").asString().matches("\\d{4}-\\d{2}-\\d{2}"))
                .as("nextBirthday Datum oder null in %s", person)
                .isTrue();
        assertThat(person.path("tagIds").isArray())
                .as("tagIds Liste in %s", person)
                .isTrue();
        assertThat(person.has("age")).as("age vorhanden in %s", person).isTrue();
        assertThat(person.path("age").isNull() || person.path("age").isIntegralNumber())
                .as("age Ganzzahl oder null in %s", person)
                .isTrue();
    }

    /** Eine JSON-Liste, die leer sein muss (nicht fehlend und nicht {@code null}). */
    protected static void assertEmptyList(JsonNode node) {
        assertThat(node.isArray()).as("Liste erwartet: %s", node).isTrue();
        assertThat(node).as("leere Liste erwartet").isEmpty();
    }

    // ---------------------------------------------------------------- Anlässe

    /** {@code GET /occasions} als Liste der {@code items}. */
    protected static List<JsonNode> listOccasions(ApiClient client) {
        ApiResponse response = client.get(OCCASIONS);
        assertThat(response.status()).as("Anlässe lesen: %s", response).isEqualTo(200);
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        return items;
    }

    /**
     * Löscht alle eigenen Anlässe ({@code CUSTOM}) des Kontos. Läuft nach {@link #deleteAllPersons(ApiClient)}; mit
     * den Personen sind auch alle Geschenke weg, das Löschen ändert also keine Einträge mehr.
     */
    protected static void deleteCustomOccasions(ApiClient client) {
        for (JsonNode occasion : listOccasions(client)) {
            if (occasion.path("kind").asString().equals("CUSTOM")) {
                ApiResponse response =
                        client.delete(OCCASIONS + "/" + occasion.path("id").asString());
                assertThat(response.status()).as("Aufräumen: %s", response).isEqualTo(204);
            }
        }
    }

    /** Der Anlass einer Art ({@code BIRTHDAY}, {@code CHRISTMAS}) des Kontos. */
    protected static JsonNode occasion(ApiClient client, String kind) {
        return listOccasions(client).stream()
                .filter(o -> o.path("kind").asString().equals(kind))
                .findFirst()
                .orElseThrow(() -> new AssertionError("kein Anlass " + kind));
    }

    /** ID des Anlasses Geburtstag dieses Kontos. */
    protected static String birthdayId(ApiClient client) {
        return occasion(client, "BIRTHDAY").path("id").asString();
    }

    /** ID des Anlasses Weihnachten dieses Kontos. */
    protected static String christmasId(ApiClient client) {
        return occasion(client, "CHRISTMAS").path("id").asString();
    }

    // ---------------------------------------------------------------- Tags (E12.3)

    /** {@code GET /tags} als Liste der {@code items}. */
    protected static List<JsonNode> listTags(ApiClient client) {
        ApiResponse response = client.get(TAGS);
        assertThat(response.status()).as("Tags lesen: %s", response).isEqualTo(200);
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        return items;
    }

    /** ID des Tags mit diesem Namen (z. B. „Kochen“) aus {@code GET /tags}. */
    protected static String tagId(ApiClient client, String name) {
        return listTags(client).stream()
                .filter(t -> t.path("name").asString().equals(name))
                .map(t -> t.path("id").asString())
                .findFirst()
                .orElseThrow(() -> new AssertionError("kein Tag " + name));
    }

    /** Werte eines JSON-Arrays als Texte. */
    protected static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(v -> values.add(v.asString()));
        return values;
    }
}
