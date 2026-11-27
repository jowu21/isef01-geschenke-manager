// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import geschenkemanager.gift.GiftReferences;
import geschenkemanager.share.ShareReferences;
import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Personen eines Kontos lesen, anlegen, ändern und löschen (E1.1, E1.2, E3.3).
 *
 * <p>Jede Methode bekommt das Konto des angemeldeten Benutzers; eine Person eines anderen Kontos gilt als nicht
 * vorhanden (404), damit sich fremde Kennungen nicht einmal bestätigen lassen (QZ-08). Anlegen, Ändern und Löschen
 * laufen je in einer Transaktion: Person und Zuweisungen werden ganz oder gar nicht gespeichert (QZ-06).
 */
@Service
public class PersonService {

    private final PersonRepository persons;
    private final PersonValidator validator;
    private final GiftReferences gifts;
    private final ShareReferences shares;
    private final Clock clock;

    PersonService(
            PersonRepository persons,
            PersonValidator validator,
            GiftReferences gifts,
            ShareReferences shares,
            Clock clock) {
        this.persons = persons;
        this.validator = validator;
        this.gifts = gifts;
        this.shares = shares;
        this.clock = clock;
    }

    /**
     * Alle Personen des Kontos, sortiert nach Name wie im deutschen Wörterbuch: ohne Unterschied von Groß- und
     * Kleinschreibung, Umlaute wie die Grundbuchstaben.
     */
    @Transactional(readOnly = true)
    public List<Person> list(UUID accountId) {
        Map<UUID, List<UUID>> occasionIds = persons.occasionIdsByPerson(accountId);
        Map<UUID, List<UUID>> tagIds = persons.tagIdsByPerson(accountId);
        LocalDate today = LocalDate.now(clock);
        Collator german = Collator.getInstance(Locale.GERMAN);
        german.setStrength(Collator.PRIMARY);
        return persons.findAll(accountId).stream()
                .sorted(Comparator.comparing(PersonRepository.Row::name, german)
                        .thenComparing(PersonRepository.Row::id))
                .map(row -> person(
                        row,
                        occasionIds.getOrDefault(row.id(), List.of()),
                        tagIds.getOrDefault(row.id(), List.of()),
                        today))
                .toList();
    }

    /** Eine Person des Kontos; 404, wenn es sie dort nicht gibt. */
    @Transactional(readOnly = true)
    public Person get(UUID accountId, UUID id) {
        PersonRepository.Row row =
                persons.find(accountId, id).orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
        List<UUID> occasionIds = persons.occasionIdsByPerson(accountId).getOrDefault(id, List.of());
        List<UUID> tagIds = persons.tagIdsByPerson(accountId).getOrDefault(id, List.of());
        return person(row, occasionIds, tagIds, LocalDate.now(clock));
    }

    /**
     * Sperrt die Person bis zum Ende der laufenden Transaktion gegen jede andere Änderung; 404, wenn es sie in diesem
     * Konto nicht gibt. Für Abläufe, die erst lesen und dann schreiben und dabei nicht zweimal gleichzeitig für
     * dieselbe Person laufen dürfen (Vorschläge übernehmen): Der zweite Aufruf wartet hier, bis der erste fertig ist.
     */
    @Transactional
    public void lock(UUID accountId, UUID id) {
        if (persons.lock(accountId, id).isEmpty()) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
    }

    /** Legt eine Person an, weist sie den genannten Anlässen zu und speichert ihre Tags. */
    @Transactional
    public Person create(UUID accountId, JsonNode body) {
        PersonData data = validator.validate(body, accountId, false);
        UUID id = UUID.randomUUID();
        persons.insert(accountId, id, data);
        persons.replaceOccasions(id, data.occasionIds());
        persons.replaceTags(id, data.tagIds());
        return get(accountId, id);
    }

    /**
     * Ändert alle Angaben der Person; die genannten Anlässe und Tags ersetzen die bisherigen. Den Geburtstag zu
     * entfernen geht nicht, solange ein Geschenk für den Geburtstag geplant ist (409 {@code BIRTHDAY_IN_USE}); Ideen
     * für den Geburtstag verlieren dabei „geplant für“ (Vertrag updatePerson).
     */
    @Transactional
    public Person update(UUID accountId, UUID id, JsonNode body) {
        // gesperrt: Niemand plant ein Geschenk für den Geburtstag, während er hier vielleicht entfernt wird
        PersonRepository.Row before =
                persons.lock(accountId, id).orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
        PersonData data = validator.validate(body, accountId, true);
        boolean birthdayRemoved = before.birthday() != null && data.birthday() == null;
        if (birthdayRemoved && gifts.birthdayInUse(accountId, id)) {
            throw ApiException.of(ProblemCode.BIRTHDAY_IN_USE);
        }
        if (!persons.update(accountId, id, data)) {
            // inzwischen von einer anderen Anfrage gelöscht
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
        persons.replaceOccasions(id, data.occasionIds());
        persons.replaceTags(id, data.tagIds());
        if (birthdayRemoved) {
            gifts.releaseBirthday(accountId, id);
        }
        return get(accountId, id);
    }

    /**
     * Löscht die Person mit allem, was an ihr hängt (E1.2): Zuweisungen, Einträge jedes Status, deren Aufgaben und die
     * Benachrichtigungen zu ihrem Geburtstag verschwinden über die Löschregeln der Datenbank mit. Teilen-Links, in
     * denen sie vorkommt, werden vorher ganz gelöscht (Vertrag deletePerson). Die Dateien der Bilder ihrer Einträge
     * werden gelöscht, sobald die Transaktion abgeschlossen ist. 404, wenn es sie in diesem Konto nicht gibt.
     *
     * <p>Zuerst wird die Person gesperrt: Ein Teilen-Link, der gerade mit ihr angelegt wird, ist dann fertig
     * gespeichert und wird hier mitgelöscht.
     */
    @Transactional
    public void delete(UUID accountId, UUID id) {
        if (persons.lock(accountId, id).isEmpty()) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
        shares.removePerson(accountId, id);
        gifts.removeImagesOfPerson(accountId, id);
        persons.delete(accountId, id);
    }

    private static Person person(PersonRepository.Row row, List<UUID> occasionIds, List<UUID> tagIds, LocalDate today) {
        Birthday birthday = row.birthday();
        return new Person(
                row.id(),
                row.name(),
                row.relation(),
                birthday,
                row.note(),
                occasionIds,
                tagIds,
                birthday == null ? null : birthday.age(today),
                birthday == null ? null : birthday.next(today));
    }
}
