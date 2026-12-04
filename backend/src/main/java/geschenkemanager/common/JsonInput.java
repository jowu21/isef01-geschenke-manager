// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * Liest die Felder eines JSON-Bodys einzeln und von Hand und sammelt dabei die Fehler je Feld ({@link FieldErrors}).
 *
 * <p>Von Hand, weil der Vertrag Unterschiede verlangt, die bei der automatischen Umwandlung in ein Java-Objekt verloren
 * gingen: Schlüssel fehlt oder ist {@code null} ({@code REQUIRED}), Datum im falschen Format ({@code MALFORMED}) oder
 * ein Datum, das es nicht gibt ({@code INVALID_DATE}). Jede Methode gibt bei einem Fehler {@code null} zurück und
 * vermerkt ihn; am Ende wirft {@link #throwIfAny()} alle auf einmal. Die Typen gelten streng wie in
 * {@link JsonConfiguration}: {@code "5"} ist keine Zahl, {@code 5} kein Text.
 */
public final class JsonInput {

    /** Frühestes erlaubtes Jahr in Datumsfeldern, wie {@code minimum: 1900} beim Geburtsjahr im Vertrag. */
    private static final int MIN_YEAR = 1900;

    private static final Pattern DATE = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");

    private static final Pattern UUID_TEXT =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final JsonNode body;
    private final FieldErrors errors = new FieldErrors();

    /** Ist der Body kein JSON-Objekt, ist die Anfrage als Ganzes nicht lesbar. */
    public JsonInput(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw ApiException.of(ProblemCode.MALFORMED_REQUEST);
        }
        this.body = body;
    }

    /** Vermerkt einen Fehler aus einer eigenen Prüfung des Aufrufers (z. B. unbekannter Verweis). */
    public void error(String field, FieldErrorCode code) {
        errors.add(field, code);
    }

    /** Wirft alle gesammelten Fehler als {@code VALIDATION_FAILED}. */
    public void throwIfAny() {
        errors.throwIfAny();
    }

    /** Ob der Schlüssel fehlt oder {@code null} ist. */
    public boolean isNullOrMissing(String key) {
        return body.path(key).isNull() || body.path(key).isMissingNode();
    }

    /** Beim Ändern ({@code PUT}): Diese Schlüssel müssen im Body stehen, auch wenn ihr Wert {@code null} sein darf. */
    public void requireKeys(String... keys) {
        for (String key : keys) {
            if (!body.has(key)) {
                errors.add(key, FieldErrorCode.REQUIRED);
            }
        }
    }

    /** Pflichtfeld: fehlt der Wert oder ist er {@code null}, ist das ein Fehler {@code REQUIRED}. */
    public void require(String key) {
        if (isNullOrMissing(key)) {
            errors.add(key, FieldErrorCode.REQUIRED);
        }
    }

    /**
     * Text ohne Leerzeichen am Rand (siehe {@link #cleanText}); {@code null}, wenn er fehlt, leer ist oder nicht passt.
     */
    public String text(String key, int maxLength, boolean required, boolean multiline) {
        JsonNode node = body.path(key);
        if (!node.isNull() && !node.isMissingNode() && !node.isString()) {
            errors.add(key, FieldErrorCode.MALFORMED);
            return null;
        }
        return cleanText(node.isString() ? node.asString() : null, key, maxLength, required, multiline, errors);
    }

    /** Kennung (UUID); {@code null}, wenn sie fehlt oder nicht passt. */
    public UUID uuid(String key) {
        JsonNode node = body.path(key);
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        return parseUuid(node, key);
    }

    /**
     * Datum im Format {@code JJJJ-MM-TT}. Anderes Format → {@code MALFORMED}; ein Jahr vor 1900 →
     * {@code OUT_OF_RANGE} (wie beim Geburtsjahr); ein Tag, den es nicht gibt (31.04., 29.02. ohne Schaltjahr) →
     * {@code INVALID_DATE}.
     */
    public LocalDate date(String key) {
        JsonNode node = body.path(key);
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        Matcher match = node.isString() ? DATE.matcher(node.asString()) : null;
        if (match == null || !match.matches()) {
            errors.add(key, FieldErrorCode.MALFORMED);
            return null;
        }
        int year = Integer.parseInt(match.group(1));
        int month = Integer.parseInt(match.group(2));
        int day = Integer.parseInt(match.group(3));
        if (year < MIN_YEAR) {
            errors.add(key, FieldErrorCode.OUT_OF_RANGE);
            return null;
        }
        if (month < 1
                || month > 12
                || day < 1
                || day > YearMonth.of(year, month).lengthOfMonth()) {
            errors.add(key, FieldErrorCode.INVALID_DATE);
            return null;
        }
        return LocalDate.of(year, month, day);
    }

    /** Ganzzahl zwischen {@code min} und {@code max}; sonst {@code OUT_OF_RANGE}, keine Ganzzahl → {@code MALFORMED}. */
    public Integer integer(String key, int min, int max) {
        JsonNode node = body.path(key);
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt()) {
            errors.add(key, FieldErrorCode.MALFORMED);
            return null;
        }
        int value = node.asInt();
        if (value < min || value > max) {
            errors.add(key, FieldErrorCode.OUT_OF_RANGE);
            return null;
        }
        return value;
    }

    /**
     * Wahrheitswert; {@code "true"} als Text ist {@code MALFORMED}. Fehlt er, ist er {@code null} oder falsch, ist das
     * Ergebnis {@code false}; ob er Pflicht ist, prüft {@link #require(String)}.
     */
    public boolean bool(String key) {
        JsonNode node = body.path(key);
        if (!node.isNull() && !node.isMissingNode() && !node.isBoolean()) {
            errors.add(key, FieldErrorCode.MALFORMED);
        }
        return node.isBoolean() && node.asBoolean();
    }

    /**
     * Wert einer Aufzählung, z. B. {@code YEARLY}; ein unbekannter Wert oder ein anderer Typ ist {@code MALFORMED}.
     */
    public <E extends Enum<E>> E enumValue(String key, Class<E> type) {
        JsonNode node = body.path(key);
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isString()) {
            for (E constant : type.getEnumConstants()) {
                if (constant.name().equals(node.asString())) {
                    return constant;
                }
            }
        }
        errors.add(key, FieldErrorCode.MALFORMED);
        return null;
    }

    /**
     * Liste von Kennungen. Jeder Eintrag muss eine UUID sein ({@code MALFORMED} an {@code key[n]}), darf nur einmal
     * vorkommen ({@code DUPLICATE} an der Wiederholung) und muss auf etwas Bekanntes zeigen ({@code UNKNOWN_REFERENCE});
     * was bekannt ist, entscheidet {@code known}, z. B. „Person dieses Kontos“. Gibt die gültigen Einträge zurück;
     * {@code null}, wenn die Liste fehlt, {@code null} ist oder keine Liste ist.
     */
    public List<UUID> uuids(String key, Predicate<UUID> known) {
        JsonNode node = body.path(key);
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (!node.isArray()) {
            errors.add(key, FieldErrorCode.MALFORMED);
            return null;
        }
        List<UUID> result = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            String field = key + "[" + i + "]";
            UUID id = parseUuid(node.get(i), field);
            if (id == null) {
                continue;
            }
            if (!seen.add(id)) {
                errors.add(field, FieldErrorCode.DUPLICATE);
            } else if (!known.test(id)) {
                errors.add(field, FieldErrorCode.UNKNOWN_REFERENCE);
            } else {
                result.add(id);
            }
        }
        return result;
    }

    /**
     * Liste von Schlüsseln (Texten), geprüft wie {@link #uuids}: Jeder Eintrag muss ein Text sein ({@code MALFORMED}
     * an {@code key[n]}), darf nur einmal vorkommen ({@code DUPLICATE} an der Wiederholung) und muss bekannt sein
     * ({@code UNKNOWN_REFERENCE}); was bekannt ist, entscheidet {@code known}. Die Texte gelten genau so, wie sie
     * dastehen, ohne Trimmen und mit Groß- und Kleinschreibung. Gibt die gültigen Einträge zurück; {@code null}, wenn
     * die Liste fehlt, {@code null} ist oder keine Liste ist.
     */
    public List<String> strings(String key, Predicate<String> known) {
        JsonNode node = body.path(key);
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (!node.isArray()) {
            errors.add(key, FieldErrorCode.MALFORMED);
            return null;
        }
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            String field = key + "[" + i + "]";
            if (!node.get(i).isString()) {
                errors.add(field, FieldErrorCode.MALFORMED);
                continue;
            }
            String value = node.get(i).asString();
            if (!seen.add(value)) {
                errors.add(field, FieldErrorCode.DUPLICATE);
            } else if (!known.test(value)) {
                errors.add(field, FieldErrorCode.UNKNOWN_REFERENCE);
            } else {
                result.add(value);
            }
        }
        return result;
    }

    /**
     * Prüft einen Text und gibt ihn ohne Leerzeichen am Rand zurück. Ein leerer Text ist {@code null} und bei
     * Pflichtfeldern der Fehler {@code REQUIRED}. Steuerzeichen (z. B. das Nullzeichen) sind nie erlaubt, in
     * mehrzeiligen Texten ausgenommen Zeilenumbruch und Tabulator; die Länge zählt in Zeichen, ein Emoji also einmal.
     *
     * <p>Die Steuerzeichen werden vor dem Trimmen geprüft: Einige (z. B. U+001F) zählen für Java als Leerraum und
     * würden sonst am Rand stillschweigend entfernt statt abgelehnt.
     */
    public static String cleanText(
            String value, String field, int maxLength, boolean required, boolean multiline, FieldErrors errors) {
        String raw = value == null ? "" : value;
        if (raw.chars().anyMatch(character -> isForbiddenControl(character, multiline))) {
            // Die Datenbank kann das Nullzeichen nicht speichern, und in einem Namen haben Steuerzeichen nichts
            // verloren
            errors.add(field, FieldErrorCode.MALFORMED);
            return null;
        }
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            if (required) {
                errors.add(field, FieldErrorCode.REQUIRED);
            }
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > maxLength) {
            errors.add(field, FieldErrorCode.TOO_LONG);
            return null;
        }
        return trimmed;
    }

    private static boolean isForbiddenControl(int character, boolean multiline) {
        boolean lineBreakOrTab = character == '\n' || character == '\r' || character == '\t';
        return Character.isISOControl(character) && !(multiline && lineBreakOrTab);
    }

    /** Kennung (UUID) aus einem Text im üblichen Format mit Bindestrichen; leer, wenn der Text keine ist. */
    public static Optional<UUID> parseUuid(String text) {
        return text != null && UUID_TEXT.matcher(text).matches()
                ? Optional.of(UUID.fromString(text))
                : Optional.empty();
    }

    private UUID parseUuid(JsonNode node, String field) {
        Optional<UUID> id = node != null && node.isString() ? parseUuid(node.asString()) : Optional.empty();
        if (id.isEmpty()) {
            errors.add(field, FieldErrorCode.MALFORMED);
        }
        return id.orElse(null);
    }
}
