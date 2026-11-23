// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.FieldErrorCode;
import geschenkemanager.common.JsonBodies;
import geschenkemanager.common.Problem.FieldError;
import geschenkemanager.occasion.Occasion;
import geschenkemanager.occasion.OccasionKind;
import geschenkemanager.occasion.OccasionRepository;
import geschenkemanager.person.PersonInput.BirthdayInput;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Prüft die Eingabe für eine Person und bereinigt sie (E1.1, E3.3; Regeln in {@code openapi.yaml}).
 *
 * <p>Die Prüfung steht hier von Hand und nicht als Annotationen an den Feldern, weil mehrere Regeln von anderen
 * Feldern, vom heutigen Datum oder von den Anlässen des Kontos abhängen. Gesammelt werden alle Fehler, je Feld aber nur
 * der erste: Wer den Tag vergisst, bekommt „Pflichtfeld“ und nicht zusätzlich „dieses Datum gibt es nicht“.
 */
@Component
class PersonValidator {

    private static final List<String> KEYS = List.of("name", "relation", "birthday", "note", "occasionIds", "tagIds");

    /** Schaltjahr, an dem ein Geburtstag ohne Jahr geprüft wird: Der 29.02. ist dann erlaubt. */
    private static final int LEAP_YEAR = 2000;

    private final JsonBodies jsonBodies;
    private final OccasionRepository occasions;
    private final Clock clock;

    PersonValidator(JsonBodies jsonBodies, OccasionRepository occasions, Clock clock) {
        this.jsonBodies = jsonBodies;
        this.occasions = occasions;
        this.clock = clock;
    }

    /**
     * Prüft den Body und gibt die bereinigten Angaben zurück; bei Fehlern {@code VALIDATION_FAILED} mit allen
     * betroffenen Feldern.
     *
     * @param allKeysRequired beim Ändern ({@code PUT}) müssen alle Schlüssel im Body stehen, auch wenn der Wert
     *     {@code null} sein darf; beim Anlegen nicht
     */
    PersonData validate(JsonNode body, UUID accountId, boolean allKeysRequired) {
        PersonInput input = jsonBodies.read(body, PersonInput.class);
        Errors errors = new Errors();

        if (allKeysRequired) {
            for (String key : KEYS) {
                if (!body.has(key)) {
                    errors.add(key, FieldErrorCode.REQUIRED);
                }
            }
            if (input.occasionIds() == null) {
                errors.add("occasionIds", FieldErrorCode.REQUIRED);
            }
            if (input.tagIds() == null) {
                errors.add("tagIds", FieldErrorCode.REQUIRED);
            }
        }

        String name = text(input.name(), "name", 200, true, false, errors);
        String relation = text(input.relation(), "relation", 100, true, false, errors);
        String note = text(input.note(), "note", 2000, false, true, errors);
        Birthday birthday = birthday(input.birthday(), body.path("birthday"), errors);
        List<UUID> occasionIds = occasionIds(input, accountId, errors);
        tagIds(input.tagIds(), errors);

        errors.throwIfAny();
        return new PersonData(name, relation, birthday, note, occasionIds);
    }

    /**
     * Text ohne Leerzeichen am Rand; ein leerer Text ist {@code null} und bei Pflichtfeldern ein Fehler.
     *
     * @param multiline ob Zeilenumbruch und Tabulator erlaubt sind (nur in der Notiz); andere Steuerzeichen sind es nie
     */
    private static String text(
            String value, String field, int maxLength, boolean required, boolean multiline, Errors errors) {
        String trimmed = value == null ? "" : value.strip();
        if (trimmed.isEmpty()) {
            if (required) {
                errors.add(field, FieldErrorCode.REQUIRED);
            }
            return null;
        }
        if (trimmed.chars().anyMatch(character -> isForbiddenControl(character, multiline))) {
            // z. B. das Nullzeichen: Die Datenbank kann es nicht speichern, und in einem Namen hat es nichts verloren
            errors.add(field, FieldErrorCode.MALFORMED);
            return null;
        }
        // gezählt werden Zeichen wie in der Datenbank; ein Emoji zählt einmal, nicht zweimal
        if (trimmed.codePointCount(0, trimmed.length()) > maxLength) {
            errors.add(field, FieldErrorCode.TOO_LONG);
        }
        return trimmed;
    }

    /** Steuerzeichen sind in Texten nicht erlaubt; in mehrzeiligen Texten ausgenommen Zeilenumbruch und Tabulator. */
    private static boolean isForbiddenControl(int character, boolean multiline) {
        boolean lineBreakOrTab = character == '\n' || character == '\r' || character == '\t';
        return Character.isISOControl(character) && !(multiline && lineBreakOrTab);
    }

    /**
     * Geburtstag: zuerst die einzelnen Felder, erst wenn die stimmen, das Datum als Ganzes (gibt es den Tag in diesem
     * Monat, liegt er in der Zukunft).
     */
    private Birthday birthday(BirthdayInput input, JsonNode node, Errors errors) {
        if (input == null) {
            return null;
        }
        int before = errors.count();
        Integer day = input.day();
        Integer month = input.month();
        Integer year = input.year();
        LocalDate today = LocalDate.now(clock);

        if (day == null) {
            errors.add("birthday.day", FieldErrorCode.REQUIRED);
        } else if (day < 1 || day > 31) {
            errors.add("birthday.day", FieldErrorCode.OUT_OF_RANGE);
        }
        if (month == null) {
            errors.add("birthday.month", FieldErrorCode.REQUIRED);
        } else if (month < 1 || month > 12) {
            errors.add("birthday.month", FieldErrorCode.OUT_OF_RANGE);
        }
        if (!node.has("year")) {
            // Das Jahr darf null sein, der Schlüssel muss aber dastehen (Schema Birthday).
            errors.add("birthday.year", FieldErrorCode.REQUIRED);
        } else if (year != null && year < 1900) {
            errors.add("birthday.year", FieldErrorCode.OUT_OF_RANGE);
        } else if (year != null && year > today.getYear()) {
            errors.add("birthday.year", FieldErrorCode.DATE_IN_FUTURE);
        }
        if (errors.count() > before) {
            return null;
        }

        if (day > YearMonth.of(year == null ? LEAP_YEAR : year, month).lengthOfMonth()) {
            errors.add("birthday", FieldErrorCode.INVALID_DATE);
            return null;
        }
        if (year != null && LocalDate.of(year, month, day).isAfter(today)) {
            errors.add("birthday", FieldErrorCode.DATE_IN_FUTURE);
            return null;
        }
        return new Birthday(day, month, year);
    }

    /**
     * Anlässe: jede ID höchstens einmal und nur Anlässe des eigenen Kontos; eine fremde ID wird wie eine unbekannte
     * behandelt (QZ-08). Wer dem Anlass Geburtstag zugewiesen ist, braucht einen Geburtstag.
     *
     * <p>Nennt die Eingabe keine Anlässe (Feld fehlt oder {@code null}; nur beim Anlegen möglich), gilt die
     * Vorbelegung aus {@code openapi.yaml}: Weihnachten immer, Geburtstag nur, wenn ein Geburtstag angegeben ist
     * (E3.6). Eine leere Liste heißt dagegen ausdrücklich „keine Zuweisung“.
     */
    private List<UUID> occasionIds(PersonInput input, UUID accountId, Errors errors) {
        List<Occasion> own = occasions.findByAccount(accountId);
        if (input.occasionIds() == null) {
            return own.stream()
                    .filter(occasion -> occasion.kind() != OccasionKind.BIRTHDAY || input.birthday() != null)
                    .map(Occasion::id)
                    .toList();
        }
        Set<UUID> seen = new HashSet<>();
        List<UUID> valid = new ArrayList<>();
        for (int i = 0; i < input.occasionIds().size(); i++) {
            UUID id = input.occasionIds().get(i);
            String field = "occasionIds[" + i + "]";
            if (id == null) {
                errors.add(field, FieldErrorCode.MALFORMED);
                continue;
            }
            if (!seen.add(id)) {
                errors.add(field, FieldErrorCode.DUPLICATE);
                continue;
            }
            Occasion occasion = own.stream()
                    .filter(candidate -> candidate.id().equals(id))
                    .findFirst()
                    .orElse(null);
            if (occasion == null) {
                errors.add(field, FieldErrorCode.UNKNOWN_REFERENCE);
                continue;
            }
            if (occasion.kind() == OccasionKind.BIRTHDAY && input.birthday() == null) {
                errors.add("birthday", FieldErrorCode.BIRTHDAY_REQUIRED);
            }
            valid.add(id);
        }
        return valid;
    }

    /**
     * Tags gibt es noch nicht: Die Liste darf fehlen oder leer sein; jede genannte ID ist deshalb unbekannt. Der
     * Vertrag sieht das Feld schon vor, damit das Frontend es nicht später nachrüsten muss.
     */
    private static void tagIds(List<UUID> tagIds, Errors errors) {
        if (tagIds == null) {
            return;
        }
        for (int i = 0; i < tagIds.size(); i++) {
            String field = "tagIds[" + i + "]";
            errors.add(field, tagIds.get(i) == null ? FieldErrorCode.MALFORMED : FieldErrorCode.UNKNOWN_REFERENCE);
        }
    }

    /** Sammelt Feldfehler; je Feld zählt nur der erste. */
    private static final class Errors {
        private final Map<String, FieldErrorCode> byField = new LinkedHashMap<>();

        void add(String field, FieldErrorCode code) {
            byField.putIfAbsent(field, code);
        }

        int count() {
            return byField.size();
        }

        void throwIfAny() {
            if (!byField.isEmpty()) {
                throw ApiException.validation(byField.entrySet().stream()
                        .map(entry -> FieldError.of(entry.getKey(), entry.getValue()))
                        .toList());
            }
        }
    }
}
