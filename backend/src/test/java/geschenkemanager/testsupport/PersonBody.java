// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Baut den JSON-Body für {@code POST /persons} ({@code PersonCreate}) und {@code PUT /persons/{id}}
 * ({@code PersonUpdate}) aus {@code openapi.yaml}. Werte {@code null} werden ausdrücklich als {@code null} gesendet;
 * {@link #without(String)} lässt einen Schlüssel ganz weg.
 */
public final class PersonBody {

    private final Map<String, Object> fields = new LinkedHashMap<>();

    private PersonBody() {}

    /**
     * Body für POST: Name und Beziehung (E1.1) und ausdrücklich {@code occasionIds: []}, damit die Vorbelegung (E3.6)
     * nicht greift; die Tests senden die Zuweisungen selbst. Der Schlüssel {@code tagIds} fehlt; beim POST ist er
     * optional, die Person hat dann keine Tags.
     */
    public static PersonBody create(String name, String relation) {
        PersonBody body = new PersonBody();
        body.fields.put("name", name);
        body.fields.put("relation", relation);
        body.fields.put("occasionIds", List.of());
        return body;
    }

    /**
     * Vollständiger Body für PUT: alle Felder, Geburtstag und Notiz {@code null}, {@code occasionIds} und
     * {@code tagIds} je {@code []} (beim PUT sind beide Schlüssel Pflicht).
     */
    public static PersonBody update(String name, String relation) {
        PersonBody body = create(name, relation);
        body.fields.remove("occasionIds");
        body.fields.put("birthday", null);
        body.fields.put("note", null);
        body.fields.put("occasionIds", List.of());
        body.fields.put("tagIds", List.of());
        return body;
    }

    /** Geburtstag; {@code year} darf {@code null} sein (ohne Jahr). */
    public PersonBody birthday(Integer day, Integer month, Integer year) {
        return set("birthday", birthdayOf(day, month, year));
    }

    /** Geburtstag als beliebiges Objekt, z. B. mit fehlendem Feld. */
    public PersonBody birthday(Map<String, Object> birthday) {
        return set("birthday", birthday);
    }

    public PersonBody note(String note) {
        return set("note", note);
    }

    public PersonBody occasionIds(List<String> occasionIds) {
        return set("occasionIds", occasionIds);
    }

    /** Interessen-Tags der Person (E12.3). */
    public PersonBody tagIds(List<String> tagIds) {
        return set("tagIds", tagIds);
    }

    /** Beliebiges Feld setzen, auch {@code null} oder ein Feld, das nur der Server setzt (z. B. {@code id}). */
    public PersonBody set(String key, Object value) {
        fields.put(key, value);
        return this;
    }

    /** Schlüssel ganz weglassen. */
    public PersonBody without(String key) {
        fields.remove(key);
        return this;
    }

    public Map<String, Object> toMap() {
        return fields;
    }

    /** Geburtstag als Objekt {@code {day, month, year}}; {@code null}-Werte werden als {@code null} gesendet. */
    public static Map<String, Object> birthdayOf(Integer day, Integer month, Integer year) {
        Map<String, Object> birthday = new LinkedHashMap<>();
        birthday.put("day", day);
        birthday.put("month", month);
        birthday.put("year", year);
        return birthday;
    }
}
