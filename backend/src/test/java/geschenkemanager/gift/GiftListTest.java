// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonBody;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Gesamtliste (E11.1; Vertrag getGiftList, Schema {@code GiftList}): alle Personen alphabetisch (wie die Personenliste:
 * ohne Groß-/Kleinschreibung, Ä wie A), je Person Ideen, Geschenke ({@code IN_PROGRESS}/{@code READY}) und vergangene
 * Geschenke, jeweils sortiert wie {@code GET /gifts}; mit Beschreibungen, ohne Notizen.
 */
@IntegrationTest
@DisplayName("Gesamtliste")
class GiftListTest extends GiftApiTestBase {

    static final String GIFT_LIST = ApiClient.API + "/gift-list";

    @Test
    @DisplayName("E11.1: Personen alphabetisch (auch ohne Einträge), je Person genau name, relation, birthday, ideas,"
            + " gifts, given – keine Notiz; Einträge vollständig mit Beschreibung, je Gruppe wie GET /gifts sortiert")
    void groupsAndOrder() {
        String christmas = christmasId(anna);
        String anton = createPerson(
                        anna,
                        PersonBody.create("anton", "Bruder")
                                .birthday(3, 4, 1990)
                                .note("Notiz-geheim"))
                .path("id")
                .asString();
        personWithoutBirthday(anna, "Zoe");
        personWithoutBirthday(anna, "Ärmel");
        personWithoutBirthday(anna, "Bea");
        createGift(anna, GiftBody.create(anton, "Buch").description("Seite 1"));
        createIdea(anna, anton, "Kerze", christmas);
        readyGift(anna, anton, "Uhr", christmas);
        inProgressGift(anna, anton, "Rad", christmas);
        givenGift(anna, anton, "Alt", "2025-12-24");
        givenGift(anna, anton, "Neu", "2026-11-01");

        ApiResponse response = anna.get(GIFT_LIST);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertThat(response.body()).doesNotContain("Notiz-geheim");
        JsonNode body = response.json();
        List<JsonNode> persons = new ArrayList<>();
        body.path("persons").forEach(persons::add);
        assertThat(persons).extracting(p -> p.path("name").asString()).containsExactly("anton", "Ärmel", "Bea", "Zoe");
        for (JsonNode person : persons) {
            assertThat(person.propertyNames())
                    .containsExactlyInAnyOrder("name", "relation", "birthday", "ideas", "gifts", "given");
        }
        JsonNode first = persons.getFirst();
        assertThat(first.path("relation").asString()).isEqualTo("Bruder");
        assertThat(first.path("birthday").path("day").asInt()).isEqualTo(3);
        assertThat(titles(first.path("ideas"))).containsExactly("Kerze", "Buch");
        assertThat(titles(first.path("gifts"))).containsExactly("Rad", "Uhr");
        assertThat(titles(first.path("given"))).containsExactly("Neu", "Alt");
        first.path("ideas").forEach(GiftApiTestBase::assertGiftSchema);
        first.path("gifts").forEach(GiftApiTestBase::assertGiftSchema);
        first.path("given").forEach(GiftApiTestBase::assertGiftSchema);
        assertThat(first.path("ideas").get(1).path("description").asString()).isEqualTo("Seite 1");
        JsonNode bea = persons.get(2);
        assertNullField(bea, "birthday");
        assertEmptyList(bea.path("ideas"));
        assertEmptyList(bea.path("gifts"));
        assertEmptyList(bea.path("given"));
    }

    @Test
    @DisplayName("QZ-08: nur Personen des eigenen Kontos; ohne Personen → persons []")
    void onlyOwnAccount() {
        createIdea(bert, personWithoutBirthday(bert, "Berts Max"), "Buch");

        ApiResponse response = anna.get(GIFT_LIST);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertEmptyList(response.json().path("persons"));
    }

    private static List<String> titles(JsonNode gifts) {
        List<String> titles = new ArrayList<>();
        gifts.forEach(g -> titles.add(g.path("title").asString()));
        return titles;
    }
}
