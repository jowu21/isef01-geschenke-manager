// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.JsonInput;
import geschenkemanager.common.ProblemCode;
import geschenkemanager.gift.GiftReferences;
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
 * Anlässe eines Kontos: feste lesen (E3.1), eigene anlegen, ändern und löschen (E3.2), Personen zuweisen (E3.3).
 *
 * <p>Wie bei Personen gilt ein Anlass eines anderen Kontos als nicht vorhanden (404, QZ-08). Geprüft wird in der
 * Reihenfolge 404 (Pfad) → 400 (Eingabe) → 409 (fester Anlass, fehlender Geburtstag). Jede ändernde Methode läuft in
 * einer Transaktion: Beim Löschen werden Anlass und betroffene Einträge ganz oder gar nicht geändert (QZ-06).
 */
@Service
public class OccasionService {

    private final OccasionRepository occasions;
    private final GiftReferences gifts;
    private final Clock clock;

    OccasionService(OccasionRepository occasions, GiftReferences gifts, Clock clock) {
        this.occasions = occasions;
        this.gifts = gifts;
        this.clock = clock;
    }

    /** Geburtstag, Weihnachten, danach eigene Anlässe nach nächstem Termin; vorbeigegangene einmalige zuletzt. */
    @Transactional(readOnly = true)
    public List<OccasionResponse> list(UUID accountId) {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<UUID>> personIds = occasions.personIdsByOccasion(accountId);
        Collator german = Collator.getInstance(Locale.GERMAN);
        german.setStrength(Collator.PRIMARY);
        // Die Reihenfolge der Aufzählung OccasionKind ist BIRTHDAY, CHRISTMAS, CUSTOM; ohne Datum (vorbei) zuletzt.
        Comparator<Occasion> order = Comparator.comparing(Occasion::kind)
                .thenComparing(occasion -> occasion.nextDate(today), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Occasion::name, german)
                .thenComparing(Occasion::id);
        return occasions.findByAccount(accountId).stream()
                .sorted(order)
                .map(occasion -> OccasionResponse.of(occasion, today, personIds.getOrDefault(occasion.id(), List.of())))
                .toList();
    }

    /** Ein Anlass des Kontos, fest oder eigen; 404, wenn es ihn dort nicht gibt. */
    @Transactional(readOnly = true)
    public OccasionResponse get(UUID accountId, UUID id) {
        Occasion occasion = find(accountId, id);
        List<UUID> personIds = occasions.personIdsByOccasion(accountId).getOrDefault(id, List.of());
        return OccasionResponse.of(occasion, LocalDate.now(clock), personIds);
    }

    /** Legt einen eigenen Anlass an, noch ohne Personen. */
    @Transactional
    public OccasionResponse create(UUID accountId, JsonNode body) {
        Input input = validate(body);
        UUID id = UUID.randomUUID();
        occasions.insertCustom(accountId, id, input.name(), input.date(), input.recurrence());
        return get(accountId, id);
    }

    /**
     * Ändert Name, Datum und Wiederholung eines eigenen Anlasses; die Zuweisungen bleiben. Ein einmaliger Anlass darf
     * auch in die Vergangenheit verlegt werden, wenn Einträge daran hängen; deren nächster Termin ist dann leer.
     */
    @Transactional
    public OccasionResponse update(UUID accountId, UUID id, JsonNode body) {
        Occasion occasion = find(accountId, id);
        Input input = validate(body);
        if (occasion.kind().isFixed()) {
            throw ApiException.of(ProblemCode.FIXED_OCCASION);
        }
        if (!occasions.updateCustom(accountId, id, input.name(), input.date(), input.recurrence())) {
            // inzwischen von einer anderen Anfrage gelöscht
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
        return get(accountId, id);
    }

    /**
     * Löscht einen eigenen Anlass. Vorher werden die Einträge gelöst, die auf ihn zeigen: Geschenke werden wieder
     * Ideen, Ideen verlieren „geplant für“, vergangene Geschenke behalten seinen Namen (Vertrag deleteOccasion).
     *
     * <p>Damit keine gleichzeitige Anfrage einen Eintrag an den Anlass hängt, während er gelöscht wird, sperrt die
     * Methode zuerst die Einträge, dann den Anlass; wer danach einen Eintrag auf ihn legen will, wartet und findet ihn
     * nicht mehr ({@code UNKNOWN_REFERENCE}).
     */
    @Transactional
    public void delete(UUID accountId, UUID id) {
        Occasion occasion = find(accountId, id);
        if (occasion.kind().isFixed()) {
            throw ApiException.of(ProblemCode.FIXED_OCCASION);
        }
        gifts.lockGiftsOf(accountId, id);
        // erst jetzt gesperrt gelesen: Name nach einer gleichzeitigen Umbenennung
        Occasion locked = occasions.lock(accountId, id).orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
        gifts.releaseOccasion(accountId, locked);
        if (!occasions.deleteCustom(accountId, id)) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
    }

    /**
     * Ersetzt die Personen des Anlasses in einem Schritt. Jede Person muss zum Konto gehören; beim Anlass Geburtstag
     * braucht jede einen Geburtstag, sonst wird gar nichts geändert (409 {@code NO_BIRTHDAY}).
     */
    @Transactional
    public OccasionResponse setPersons(UUID accountId, UUID id, JsonNode body) {
        // Sperren in derselben Reihenfolge wie beim Ändern einer Person: erst die Personen, dann der Anlass. Die
        // Sperre auf dem Anlass lässt zwei gleichzeitige Zuweisungen nacheinander laufen.
        Map<UUID, Boolean> hasBirthday = occasions.lockPersonsWithBirthday(accountId);
        Occasion occasion = occasions.lock(accountId, id).orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
        JsonInput input = new JsonInput(body);
        input.require("personIds");
        List<UUID> personIds = input.uuids("personIds", hasBirthday::containsKey);
        input.throwIfAny();

        if (occasion.kind() == OccasionKind.BIRTHDAY
                && personIds.stream().anyMatch(personId -> !hasBirthday.get(personId))) {
            throw ApiException.of(ProblemCode.NO_BIRTHDAY);
        }
        occasions.replacePersons(id, personIds);
        return get(accountId, id);
    }

    private Occasion find(UUID accountId, UUID id) {
        return occasions.find(accountId, id).orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
    }

    /**
     * Name, Datum und Wiederholung eines eigenen Anlasses ({@code OccasionInput}); alle drei Pflicht. Felder, die nur
     * der Server setzt ({@code kind}, {@code personIds} …), werden nicht gelesen.
     */
    private static Input validate(JsonNode body) {
        JsonInput input = new JsonInput(body);
        String name = input.text("name", 200, true, false);
        input.require("date");
        LocalDate date = input.date("date");
        input.require("recurrence");
        Recurrence recurrence = input.enumValue("recurrence", Recurrence.class);
        input.throwIfAny();
        return new Input(name, date, recurrence);
    }

    /** Geprüfte Eingabe für einen eigenen Anlass. */
    private record Input(String name, LocalDate date, Recurrence recurrence) {}
}
