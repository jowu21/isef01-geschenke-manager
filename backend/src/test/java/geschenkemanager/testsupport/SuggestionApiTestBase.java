// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Grundlage der Tests für Vorschläge (E12.1, E12.2, E12.5, E12.8, E12.9, ENT-05; Vertrag listSuggestions,
 * acceptSuggestions): wie {@link GiftApiTestBase}, dazu Personen mit Beiträgen zu einem Thema.
 *
 * <p>Die Tests kennen nur Schlüssel, Titel und Stichwörter aus dem Ideenkatalog (Entwurf zu PR 5), nie die Punkte.
 * Das Thema eines Vorschlags steht im Schlüssel vor dem ersten Bindestrich ({@code kochen-gewuerzset} → Kochen).
 * Reihenfolgen werden deshalb je Thema geprüft: Das stärkere Thema steht vorne, kein Vorschlag des schwächeren steht
 * vor einem des stärkeren.
 */
public abstract class SuggestionApiTestBase extends GiftApiTestBase {

    /** Form eines Schlüssels laut Katalog: {@code thema-kurzname}, klein, mit Bindestrich. */
    public static final String KEY_PATTERN = "[a-z]+-[a-z0-9]+(-[a-z0-9]+)*";

    /**
     * Ein Eintrag je Thema, dessen Titel genau ein Stichwort genau dieses Themas enthält und kein Titel des Katalogs
     * ist (Ideenkatalog, Abschnitt „In den Tests verwendet“).
     */
    public static final Map<String, String> TITLE_FOR_THEME = Map.of(
            "Kochen", "Gusseisenpfanne",
            "Lesen", "Kriminalroman",
            "Sport", "Laufschuhe",
            "Technik", "Handyhülle",
            "Musik", "Konzertkarten");

    /** Art des Beitrags einer Person zu einem Thema. */
    public enum Kind {
        /** Geschenkidee mit Treffer im Titel. */
        IDEA,
        /** vergangenes Geschenk mit Reaktion 5. */
        GIVEN_5,
        /** vergangenes Geschenk mit Reaktion 3. */
        GIVEN_3,
        /** vergangenes Geschenk ohne Reaktion. */
        GIVEN_NONE,
        /** vergangenes Geschenk mit Reaktion 2. */
        GIVEN_2,
        /** vergangenes Geschenk mit Reaktion 1 (hat nicht gefallen). */
        GIVEN_1,
        /** Interessen-Tag der Person. */
        TAG
    }

    /** Ein Beitrag: Thema (Name des Tags, z. B. „Musik“) und Art. */
    public record Contribution(String theme, Kind kind) {}

    protected static Contribution c(String theme, Kind kind) {
        return new Contribution(theme, kind);
    }

    protected static String suggestionsPath(String personId) {
        return PERSONS + "/" + personId + "/suggestions";
    }

    /**
     * Legt eine Person mit diesen Beiträgen an: Interessen-Tags beim Anlegen, dann je Beitrag ein Eintrag mit dem
     * Titel aus {@link #TITLE_FOR_THEME} (vergangene Geschenke vom 01.11.2026). Gibt die ID zurück.
     */
    protected static String personWith(ApiClient client, String name, Contribution... contributions) {
        List<String> tagIds = new ArrayList<>();
        for (Contribution contribution : contributions) {
            if (contribution.kind() == Kind.TAG) {
                tagIds.add(tagId(client, contribution.theme()));
            }
        }
        // Tags (SHOULD) nur, wenn ein Beitrag sie verlangt: Ohne TAG ruft der Test weder GET /tags auf noch sendet er
        // tagIds, damit die Vorschläge (MUST) auch ohne Tags prüfbar bleiben.
        PersonBody body = PersonBody.create(name, "Freund");
        if (!tagIds.isEmpty()) {
            body.tagIds(tagIds);
        }
        String person = createPerson(client, body).path("id").asString();
        for (Contribution contribution : contributions) {
            String title = TITLE_FOR_THEME.get(contribution.theme());
            GiftBody given = GiftBody.create(person, title).givenDate("2026-11-01");
            switch (contribution.kind()) {
                case IDEA -> createIdea(client, person, title);
                case GIVEN_5 -> createGift(client, given.reaction(5));
                case GIVEN_3 -> createGift(client, given.reaction(3));
                case GIVEN_NONE -> createGift(client, given);
                case GIVEN_2 -> createGift(client, given.reaction(2));
                case GIVEN_1 -> createGift(client, given.reaction(1));
                case TAG -> {}
            }
        }
        return person;
    }

    /**
     * {@code GET /persons/{id}/suggestions}; erwartet 200 und prüft die Form: höchstens 10, je genau {@code key},
     * {@code title}, {@code reason}, Schlüssel in Katalogform und ohne Doppelte, Titel nicht leer. {@code reason} ist
     * Text oder {@code null} (Vertrag, E12.8 ist SHOULD); nur {@code SuggestionsTest#interestTagOnly} verlangt Text.
     */
    protected static List<JsonNode> suggestions(ApiClient client, String personId) {
        ApiResponse response = client.get(suggestionsPath(personId));
        assertThat(response.status()).as("Vorschläge: %s", response).isEqualTo(200);
        assertThat(response.json().propertyNames()).containsExactly("items");
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        assertThat(items).as("höchstens 10 Vorschläge").hasSizeLessThanOrEqualTo(10);
        for (JsonNode item : items) {
            assertThat(item.propertyNames()).containsExactlyInAnyOrder("key", "title", "reason");
            assertThat(item.path("key").asString()).as("key in %s", item).matches(KEY_PATTERN);
            assertThat(item.path("title").asString()).as("title in %s", item).isNotBlank();
            assertThat(item.has("reason")).as("reason vorhanden in %s", item).isTrue();
            assertThat(item.path("reason").isNull() || item.path("reason").isString())
                    .as("reason Text oder null in %s", item)
                    .isTrue();
        }
        assertThat(keys(items)).as("Schlüssel ohne Doppelte").doesNotHaveDuplicates();
        return items;
    }

    /** Schlüssel der Vorschläge in der gelieferten Reihenfolge. */
    protected static List<String> keys(List<JsonNode> suggestions) {
        return suggestions.stream().map(s -> s.path("key").asString()).toList();
    }

    /** Schlüssel der Vorschläge für die Person. */
    protected static List<String> suggestionKeys(ApiClient client, String personId) {
        return keys(suggestions(client, personId));
    }

    /** Thema eines Schlüssels als Name des Tags ({@code musik-kopfhoerer} → „Musik“). */
    protected static String theme(String key) {
        String prefix = key.substring(0, key.indexOf('-'));
        return Character.toUpperCase(prefix.charAt(0)) + prefix.substring(1);
    }

    /** Themen der Schlüssel in der gelieferten Reihenfolge. */
    protected static List<String> themes(List<String> keys) {
        return keys.stream().map(SuggestionApiTestBase::theme).toList();
    }

    /**
     * Das Thema {@code higher} steht vorne: Der erste Vorschlag ist aus {@code higher}, und kein Vorschlag aus
     * {@code lower} steht vor einem aus {@code higher}. Vorschläge anderer Themen gibt es nicht.
     */
    protected static void assertRankedBefore(List<String> keys, String higher, String lower) {
        List<String> themes = themes(keys);
        assertThat(themes).as("Themen von %s", keys).isNotEmpty().isSubsetOf(higher, lower);
        assertThat(themes.getFirst()).as("erstes Thema in %s", keys).isEqualTo(higher);
        int lastHigher = themes.lastIndexOf(higher);
        int firstLower = themes.indexOf(lower);
        if (firstLower >= 0) {
            assertThat(firstLower)
                    .as("%s erst nach allen aus %s in %s", lower, higher, keys)
                    .isGreaterThan(lastHigher);
        }
    }

    /** {@code POST /persons/{id}/suggestions/accept} mit diesen Schlüsseln. */
    protected static ApiResponse accept(ApiClient client, String personId, List<String> keys) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("keys", keys);
        return client.post(suggestionsPath(personId) + "/accept", body);
    }

    /** Wie {@link #accept}; erwartet 200 und gibt die angelegten Ideen zurück. */
    protected static List<JsonNode> acceptOk(ApiClient client, String personId, List<String> keys) {
        ApiResponse response = accept(client, personId, keys);
        assertThat(response.status()).as("übernehmen: %s", response).isEqualTo(200);
        assertThat(response.json().propertyNames()).containsExactly("items");
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        items.forEach(GiftApiTestBase::assertGiftSchema);
        return items;
    }
}
