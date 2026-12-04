// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.tag;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonBody;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Tags (E12.3, SHOULD; Vertrag listTags, {@code tagIds} an Person und Eintrag): {@code GET /tags} liefert genau die
 * fünf Interessen-Tags Kochen, Lesen, Sport, Technik, Musik, global mit festen IDs (Regel Backend, keine Kosten-Tags).
 * {@code tagIds} wird an Personen und Einträgen gespeichert; unbekannt → {@code UNKNOWN_REFERENCE}, doppelt →
 * {@code DUPLICATE}, je mit Index; {@code []} leert.
 *
 * <p>Nicht erneut geprüft (an anderer Stelle): Tag-ID unbekannt an Index 0 und {@code null} als Eintrag
 * ({@code CreatePersonTest}, {@code UpdatePersonTest}, {@code CreateGiftTest}), {@code tagIds} fehlt oder {@code null}
 * beim PUT ({@code UpdatePersonTest}, {@code UpdateGiftTest}), 401 ohne Anmeldung ({@code SessionTest}).
 */
@IntegrationTest
@DisplayName("Tags")
class TagsTest extends GiftApiTestBase {

    static final Set<String> INTEREST_TAGS = Set.of("Kochen", "Lesen", "Sport", "Technik", "Musik");

    // ---------------------------------------------------------------- GET /tags

    @Test
    @DisplayName("E12.3, Regel Backend: GET /tags → genau die 5 Interessen-Tags mit Gruppe „interesse“, UUIDs;"
            + " für beide Konten und bei jedem Abruf dieselben IDs (global, fest)")
    void listsExactlyTheFiveInterestTags() {
        List<JsonNode> tags = listTags(anna);

        assertThat(tags).hasSize(5);
        assertThat(tags.stream().map(t -> t.path("name").asString()).collect(Collectors.toSet()))
                .isEqualTo(INTEREST_TAGS);
        for (JsonNode tag : tags) {
            assertThat(tag.propertyNames()).containsExactlyInAnyOrder("id", "name", "group");
            assertThat(UUID.fromString(tag.path("id").asString())).isNotNull();
            assertThat(tag.path("group").asString()).as("group in %s", tag).isEqualTo("interesse");
        }
        assertThat(tags.stream().map(t -> t.path("id").asString()).distinct()).hasSize(5);
        assertThat(listTags(bert)).as("dieselben Tags für bert").isEqualTo(tags);
        assertThat(listTags(anna)).as("zweiter Abruf").isEqualTo(tags);
    }

    // ---------------------------------------------------------------- an Personen

    @Test
    @DisplayName("E12.3: Person mit Tags anlegen → 201 mit tagIds; PUT ersetzt; PUT mit [] leert; GET liefert jeweils"
            + " den gespeicherten Stand")
    void personTagsAreStoredReplacedAndCleared() {
        String kochen = tagId(anna, "Kochen");
        String lesen = tagId(anna, "Lesen");
        String sport = tagId(anna, "Sport");

        JsonNode created = createPerson(anna, PersonBody.create("Max", "Bruder").tagIds(List.of(kochen, lesen)));

        assertPersonSchema(created);
        assertThat(strings(created.path("tagIds"))).containsExactlyInAnyOrder(kochen, lesen);
        String path = PERSONS + "/" + id(created);
        assertThat(strings(anna.get(path).json().path("tagIds"))).containsExactlyInAnyOrder(kochen, lesen);

        JsonNode replaced = ok(
                anna.put(
                        path,
                        PersonBody.update("Max", "Bruder")
                                .tagIds(List.of(sport))
                                .toMap()),
                "Tags ersetzen");
        assertThat(strings(replaced.path("tagIds"))).containsExactly(sport);
        assertThat(strings(listPersons(anna).getFirst().path("tagIds"))).containsExactly(sport);

        JsonNode cleared = ok(anna.put(path, PersonBody.update("Max", "Bruder").toMap()), "Tags leeren");
        assertEmptyList(cleared.path("tagIds"));
        assertEmptyList(anna.get(path).json().path("tagIds"));
    }

    // ---------------------------------------------------------------- an Einträgen

    @Test
    @DisplayName("E12.3: Idee mit Tag → 201 mit tagIds; PUT mit unveränderten Werten behält ihn, PUT mit [] leert;"
            + " auch ein vergangenes Geschenk trägt Tags")
    void giftTagsAreStoredKeptAndCleared() {
        String musik = tagId(anna, "Musik");
        String technik = tagId(anna, "Technik");
        String max = personWithoutBirthday(anna, "Max");

        JsonNode idea = createGift(anna, GiftBody.create(max, "Konzertkarten").tagIds(List.of(musik, technik)));

        assertGiftSchema(idea);
        assertThat(strings(idea.path("tagIds"))).containsExactlyInAnyOrder(musik, technik);
        JsonNode kept = ok(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).description("neu").toMap()),
                "ändern");
        assertThat(strings(kept.path("tagIds"))).containsExactlyInAnyOrder(musik, technik);
        JsonNode cleared = ok(
                anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(kept).tagIds(List.of()).toMap()),
                "Tags leeren");
        assertEmptyList(cleared.path("tagIds"));
        assertEmptyList(getGift(anna, id(idea)).path("tagIds"));

        JsonNode given = createGift(
                anna, GiftBody.create(max, "Platte").givenDate("2026-11-01").tagIds(List.of(musik)));
        assertThat(given.path("status").asString()).isEqualTo("GIVEN");
        assertThat(strings(given.path("tagIds"))).containsExactly(musik);
    }

    // ---------------------------------------------------------------- Fehler

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"Person anlegen, doppelt", "Eintrag ändern, doppelt", "Eintrag anlegen, unbekannt"})
    @DisplayName("Regel Backend (wie occasionIds): zweiter Tag doppelt → 400 DUPLICATE an tagIds[1], unbekannt → 400"
            + " UNKNOWN_REFERENCE an tagIds[1]; nichts angelegt bzw. unverändert")
    void invalidSecondTag(String target, String problem) {
        String kochen = tagId(anna, "Kochen");
        String second = problem.equals("doppelt") ? kochen : UUID.randomUUID().toString();
        List<String> tagIds = List.of(kochen, second);
        String code = problem.equals("doppelt") ? "DUPLICATE" : "UNKNOWN_REFERENCE";

        switch (target) {
            case "Person anlegen" -> {
                assertFieldError(
                        anna.post(
                                PERSONS,
                                PersonBody.create("Max", "Bruder")
                                        .tagIds(tagIds)
                                        .toMap()),
                        "tagIds[1]",
                        code);
                assertThat(listPersons(anna)).as("keine Person angelegt").isEmpty();
            }
            case "Eintrag anlegen" -> {
                String max = personWithoutBirthday(anna, "Max");
                assertFieldError(
                        anna.post(
                                GIFTS,
                                GiftBody.create(max, "Buch").tagIds(tagIds).toMap()),
                        "tagIds[1]",
                        code);
                assertThat(listGifts(anna)).as("kein Eintrag angelegt").isEmpty();
            }
            case "Eintrag ändern" -> {
                JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
                ApiResponse response = anna.put(
                        giftPath(id(idea)),
                        GiftBody.updateOf(idea).tagIds(tagIds).toMap());
                assertFieldError(response, "tagIds[1]", code);
                assertThat(getGift(anna, id(idea))).as("unverändert").isEqualTo(idea);
            }
            default -> throw new IllegalArgumentException(target);
        }
    }

    // ---------------------------------------------------------------- Löschen

    @Test
    @DisplayName("QZ-06: Person mit Tags und Eintrag mit Tag löschen → keine Zeile nennt Person oder Eintrag mehr"
            + " (auch nicht die Zuordnung zu Tags); die Tags selbst bleiben")
    void deletingPersonRemovesTagAssignments() {
        String kochen = tagId(anna, "Kochen");
        JsonNode max = createPerson(anna, PersonBody.create("Max", "Bruder").tagIds(List.of(kochen)));
        JsonNode idea = createGift(anna, GiftBody.create(id(max), "Pfanne").tagIds(List.of(kochen)));

        assertThat(anna.delete(PERSONS + "/" + id(max)).status()).isEqualTo(204);

        assertThat(tablesMentioning(List.of(id(max), id(idea)))).isEmpty();
        assertThat(listTags(anna)).hasSize(5);
    }
}
