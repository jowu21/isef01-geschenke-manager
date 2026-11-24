// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Baut den JSON-Body für {@code POST /occasions} und {@code PUT /occasions/{id}} ({@code OccasionInput} in
 * {@code openapi.yaml}). Werte {@code null} werden ausdrücklich als {@code null} gesendet; {@link #without(String)}
 * lässt einen Schlüssel ganz weg.
 */
public final class OccasionBody {

    private final Map<String, Object> fields = new LinkedHashMap<>();

    private OccasionBody() {}

    /** Alle drei Pflichtfelder; {@code date} als Text {@code YYYY-MM-DD}, {@code recurrence} YEARLY oder ONCE. */
    public static OccasionBody of(String name, String date, String recurrence) {
        OccasionBody body = new OccasionBody();
        body.fields.put("name", name);
        body.fields.put("date", date);
        body.fields.put("recurrence", recurrence);
        return body;
    }

    /** Beliebiges Feld setzen, auch {@code null} oder ein Feld, das nur der Server setzt (z. B. {@code kind}). */
    public OccasionBody set(String key, Object value) {
        fields.put(key, value);
        return this;
    }

    /** Schlüssel ganz weglassen. */
    public OccasionBody without(String key) {
        fields.remove(key);
        return this;
    }

    public Map<String, Object> toMap() {
        return fields;
    }
}
