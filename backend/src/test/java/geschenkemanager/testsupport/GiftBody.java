// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Baut den JSON-Body für {@code POST /gifts} ({@code GiftCreate}) und {@code PUT /gifts/{id}} ({@code GiftUpdate})
 * aus {@code openapi.yaml}. Werte {@code null} werden ausdrücklich als {@code null} gesendet; {@link #without(String)}
 * lässt einen Schlüssel ganz weg.
 */
public final class GiftBody {

    private final Map<String, Object> fields = new LinkedHashMap<>();

    private GiftBody() {}

    /** Body für POST nur mit den Pflichtfeldern Person und Titel (E8.1); alle anderen Schlüssel fehlen. */
    public static GiftBody create(String personId, String title) {
        GiftBody body = new GiftBody();
        body.fields.put("personId", personId);
        body.fields.put("title", title);
        return body;
    }

    /**
     * Vollständiger Body für PUT (alle Schlüssel Pflicht): Titel, sonst alles {@code null} und {@code tagIds: []}.
     * Passt zu einer Idee ohne „geplant für“.
     */
    public static GiftBody update(String title) {
        GiftBody body = new GiftBody();
        body.fields.put("title", title);
        body.fields.put("description", null);
        body.fields.put("url", null);
        body.fields.put("occasionId", null);
        body.fields.put("tagIds", List.of());
        body.fields.put("givenDate", null);
        body.fields.put("reaction", null);
        return body;
    }

    /** Vollständiger Body für PUT mit den aktuellen Werten eines Eintrags; Tests ändern dann gezielt ein Feld. */
    public static GiftBody updateOf(JsonNode gift) {
        GiftBody body = update(gift.path("title").asString());
        body.fields.put("description", textOrNull(gift.path("description")));
        body.fields.put("url", textOrNull(gift.path("url")));
        body.fields.put("occasionId", textOrNull(gift.path("occasionId")));
        List<String> tagIds = new ArrayList<>();
        gift.path("tagIds").forEach(t -> tagIds.add(t.asString()));
        body.fields.put("tagIds", tagIds);
        body.fields.put("givenDate", textOrNull(gift.path("givenDate")));
        body.fields.put(
                "reaction",
                gift.path("reaction").isNull() ? null : gift.path("reaction").asInt());
        return body;
    }

    public GiftBody title(String title) {
        return set("title", title);
    }

    public GiftBody description(String description) {
        return set("description", description);
    }

    public GiftBody url(String url) {
        return set("url", url);
    }

    public GiftBody occasionId(String occasionId) {
        return set("occasionId", occasionId);
    }

    public GiftBody givenDate(String givenDate) {
        return set("givenDate", givenDate);
    }

    public GiftBody reaction(Integer reaction) {
        return set("reaction", reaction);
    }

    /** Tags des Eintrags (E12.3). */
    public GiftBody tagIds(List<String> tagIds) {
        return set("tagIds", tagIds);
    }

    /** Beliebiges Feld setzen, auch {@code null} oder ein Feld, das nur der Server setzt (z. B. {@code status}). */
    public GiftBody set(String key, Object value) {
        fields.put(key, value);
        return this;
    }

    /** Schlüssel ganz weglassen. */
    public GiftBody without(String key) {
        fields.remove(key);
        return this;
    }

    public Map<String, Object> toMap() {
        return fields;
    }

    private static String textOrNull(JsonNode node) {
        return node.isNull() || node.isMissingNode() ? null : node.asString();
    }
}
