// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import geschenkemanager.common.FieldErrorCode;
import geschenkemanager.common.FieldErrors;
import geschenkemanager.common.JsonBodies;
import geschenkemanager.common.JsonInput;
import geschenkemanager.occasion.Occasion;
import geschenkemanager.occasion.OccasionKind;
import geschenkemanager.occasion.OccasionRepository;
import geschenkemanager.person.PersonInput.BirthdayInput;
import geschenkemanager.tag.TagRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
    private final TagRepository tags;
    private final Clock clock;

    PersonValidator(JsonBodies jsonBodies, OccasionRepository occasions, TagRepository tags, Clock clock) {
        this.jsonBodies = jsonBodies;
        this.occasions = occasions;
        this.tags = tags;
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
        FieldErrors errors = new FieldErrors();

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

        String name = JsonInput.cleanText(input.name(), "name", 200, true, false, errors);
        String relation = JsonInput.cleanText(input.relation(), "relation", 100, true, false, errors);
        String note = JsonInput.cleanText(input.note(), "note", 2000, false, true, errors);
        Birthday birthday = birthday(input.birthday(), body.path("birthday"), errors);
        List<UUID> occasionIds = occasionIds(input, accountId, errors);
        List<UUID> tagIds = tagIds(input.tagIds(), errors);

        errors.throwIfAny();
        return new PersonData(name, relation, birthday, note, occasionIds, tagIds);
    }

    /**
     * Geburtstag: zuerst die einzelnen Felder, erst wenn die stimmen, das Datum als Ganzes (gibt es den Tag in diesem
     * Monat, liegt er in der Zukunft).
     */
    private Birthday birthday(BirthdayInput input, JsonNode node, FieldErrors errors) {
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
     * (E3.6); eigene Anlässe nie. Eine leere Liste heißt dagegen ausdrücklich „keine Zuweisung“.
     */
    private List<UUID> occasionIds(PersonInput input, UUID accountId, FieldErrors errors) {
        // zum Lesen gesperrt: Kein Anlass verschwindet, während die Person ihm zugewiesen wird
        List<Occasion> own = occasions.lockByAccountShared(accountId);
        if (input.occasionIds() == null) {
            return own.stream()
                    .filter(occasion -> occasion.kind() == OccasionKind.CHRISTMAS
                            || (occasion.kind() == OccasionKind.BIRTHDAY && input.birthday() != null))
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
     * Tags: jede ID höchstens einmal und nur Tags, die es gibt (E12.3). Die Liste darf beim Anlegen fehlen, dann hat
     * die Person keine Tags. Eine leere Liste leert sie.
     */
    private List<UUID> tagIds(List<UUID> tagIds, FieldErrors errors) {
        if (tagIds == null) {
            return List.of();
        }
        Set<UUID> known = tags.findAllIds();
        Set<UUID> seen = new HashSet<>();
        List<UUID> valid = new ArrayList<>();
        for (int i = 0; i < tagIds.size(); i++) {
            UUID id = tagIds.get(i);
            String field = "tagIds[" + i + "]";
            if (id == null) {
                errors.add(field, FieldErrorCode.MALFORMED);
            } else if (!seen.add(id)) {
                errors.add(field, FieldErrorCode.DUPLICATE);
            } else if (!known.contains(id)) {
                errors.add(field, FieldErrorCode.UNKNOWN_REFERENCE);
            } else {
                valid.add(id);
            }
        }
        return valid;
    }
}
