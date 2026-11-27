// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.FieldErrorCode;
import geschenkemanager.common.JsonInput;
import geschenkemanager.common.ProblemCode;
import geschenkemanager.image.ImageStore;
import geschenkemanager.occasion.Occasion;
import geschenkemanager.occasion.OccasionKind;
import geschenkemanager.occasion.OccasionRepository;
import geschenkemanager.person.Birthday;
import geschenkemanager.share.ShareReferences;
import geschenkemanager.tag.TagRepository;
import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Einträge eines Kontos lesen, anlegen, ändern, löschen und ihren Status wechseln (ENT-01): Idee → Geschenk
 * ({@code convert}), → vergangenes Geschenk ({@code give}), Geschenk → Idee ({@code revert}).
 *
 * <p>Geprüft wird in der Reihenfolge 404 (Eintrag im Pfad) → 400 (Eingabe) → 409 Statusübergang → 409 Anlass. Ein
 * Eintrag, eine Person oder ein Anlass eines anderen Kontos gilt als nicht vorhanden (QZ-08): im Pfad 404, im Body
 * {@code UNKNOWN_REFERENCE}. Jede ändernde Methode läuft in einer Transaktion; wer einen bestehenden Eintrag ändert,
 * sperrt ihn vorher ({@link GiftRepository#lock}), Person und Anlass werden zum Lesen gesperrt.
 */
@Service
public class GiftService {

    private static final List<String> UPDATE_KEYS =
            List.of("title", "description", "url", "occasionId", "tagIds", "givenDate", "reaction");

    private final GiftRepository gifts;
    private final OccasionRepository occasions;
    private final ShareReferences shares;
    private final TagRepository tags;
    private final ImageStore images;
    private final Clock clock;

    GiftService(
            GiftRepository gifts,
            OccasionRepository occasions,
            ShareReferences shares,
            TagRepository tags,
            ImageStore images,
            Clock clock) {
        this.gifts = gifts;
        this.occasions = occasions;
        this.shares = shares;
        this.tags = tags;
        this.images = images;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- lesen

    /**
     * Alle Einträge des Kontos oder einer Person. Zuerst die offenen mit Termin (frühester zuerst), dann die offenen
     * ohne Termin, dann die vergangenen (neueste zuerst); bei Gleichstand nach Titel.
     */
    @Transactional(readOnly = true)
    public List<Gift> list(UUID accountId, String personFilter) {
        UUID personId = null;
        if (personFilter != null) {
            // streng wie im Body: auch ein leerer Wert (?personId=) ist keine Kennung
            personId = JsonInput.parseUuid(personFilter)
                    .orElseThrow(() -> ApiException.validation("personId", FieldErrorCode.MALFORMED));
            if (gifts.findRecipient(accountId, personId).isEmpty()) {
                throw ApiException.validation("personId", FieldErrorCode.UNKNOWN_REFERENCE);
            }
        }
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<Task>> tasks = gifts.tasksByGift(accountId);
        Map<UUID, List<UUID>> tagIds = gifts.tagIdsByGift(accountId);
        return gifts.findAll(accountId, personId).stream()
                .map(row -> Gift.of(
                        row, tasks.getOrDefault(row.id(), List.of()), tagIds.getOrDefault(row.id(), List.of()), today))
                .sorted(listOrder())
                .toList();
    }

    /** Ein Eintrag des Kontos; 404, wenn es ihn dort nicht gibt. */
    @Transactional(readOnly = true)
    public Gift get(UUID accountId, UUID id) {
        GiftRepository.Row row = gifts.find(accountId, id).orElseThrow(GiftService::notFound);
        return Gift.of(row, gifts.tasks(id), gifts.tagIds(id), LocalDate.now(clock));
    }

    // ---------------------------------------------------------------- anlegen, ändern, löschen

    /**
     * Ohne {@code givenDate} eine neue Idee mit der Aufgabe „Besorgen“ (E8.1), mit {@code givenDate} ein vergangenes
     * Geschenk ohne Aufgabe (E2.1).
     */
    @Transactional
    public Gift create(UUID accountId, JsonNode body) {
        JsonInput input = new JsonInput(body);
        input.require("personId");
        UUID personId = input.uuid("personId");
        // gesperrt, damit die Person nicht gleichzeitig gelöscht wird
        GiftRepository.Recipient person = personId == null
                ? null
                : gifts.lockRecipient(accountId, personId).orElse(null);
        if (personId != null && person == null) {
            input.error("personId", FieldErrorCode.UNKNOWN_REFERENCE);
        }
        Fields fields = fields(input, accountId);
        LocalDate givenDate = givenDate(input);
        Integer reaction = input.integer("reaction", 1, 5);
        if (reaction != null && input.isNullOrMissing("givenDate")) {
            input.error("reaction", FieldErrorCode.NOT_ALLOWED);
        }
        input.throwIfAny();

        if (givenDate == null) {
            requireBirthday(fields.occasion(), person.birthday());
        }
        UUID id = UUID.randomUUID();
        Phase phase = givenDate == null ? Phase.IDEA : Phase.GIVEN;
        OffsetDateTime createdAt = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        gifts.insert(accountId, id, personId, phase, fields.content(), givenDate, reaction, createdAt);
        gifts.replaceTags(id, fields.tagIds());
        if (phase == Phase.IDEA) {
            gifts.insertTask(id, Task.DEFAULT_TEXT);
        }
        return get(accountId, id);
    }

    /**
     * Legt für die Person eine Idee an, die nur einen Titel hat, mit der Aufgabe „Besorgen“. So werden Vorschläge
     * übernommen (E12.2); der Titel kommt dort aus dem Katalog und ist schon geprüft. 404, wenn es die Person in
     * diesem Konto nicht gibt.
     */
    @Transactional
    public Gift createIdea(UUID accountId, UUID personId, String title) {
        // gesperrt, damit die Person nicht gleichzeitig gelöscht wird
        if (gifts.lockRecipient(accountId, personId).isEmpty()) {
            throw notFound();
        }
        UUID id = UUID.randomUUID();
        OffsetDateTime createdAt = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        GiftRepository.Content content = new GiftRepository.Content(title, null, null, null);
        gifts.insert(accountId, id, personId, Phase.IDEA, content, null, null, createdAt);
        gifts.insertTask(id, Task.DEFAULT_TEXT);
        return get(accountId, id);
    }

    /**
     * Ändert den Inhalt; der Status bleibt (Vertrag updateGift). Alle Schlüssel sind Pflicht, welche Werte erlaubt
     * sind, hängt vom Status ab.
     */
    @Transactional
    public Gift update(UUID accountId, UUID id, JsonNode body) {
        GiftRepository.Row row = lock(accountId, id);
        JsonInput input = new JsonInput(body);
        input.requireKeys(UPDATE_KEYS.toArray(String[]::new));
        input.require("tagIds");
        UUID personId = input.uuid("personId");
        if (personId != null && !personId.equals(row.personId())) {
            input.error("personId", FieldErrorCode.NOT_CHANGEABLE);
        }
        Fields fields = fields(input, accountId);
        LocalDate givenDate = input.date("givenDate");
        Integer reaction = input.integer("reaction", 1, 5);
        LocalDate today = LocalDate.now(clock);
        switch (row.phase()) {
            case IDEA, GIFT -> {
                if (givenDate != null) {
                    input.error("givenDate", FieldErrorCode.NOT_ALLOWED);
                }
                if (reaction != null) {
                    input.error("reaction", FieldErrorCode.NOT_ALLOWED);
                }
                if (row.phase() == Phase.GIFT && input.isNullOrMissing("occasionId")) {
                    // zurück zur Idee nur über revert
                    input.error("occasionId", FieldErrorCode.NOT_ALLOWED);
                }
            }
            case GIVEN -> {
                if (input.isNullOrMissing("givenDate")) {
                    input.error("givenDate", FieldErrorCode.NOT_ALLOWED);
                } else if (givenDate != null && givenDate.isAfter(today)) {
                    input.error("givenDate", FieldErrorCode.DATE_IN_FUTURE);
                }
            }
        }
        input.throwIfAny();

        Occasion occasion = fields.occasion();
        if (row.phase() != Phase.GIVEN) {
            requireBirthday(occasion, row.personBirthday());
        }
        boolean occasionChanged = occasion != null
                && (row.occasion() == null
                        || !occasion.id().equals(row.occasion().id()));
        if (row.phase() == Phase.GIFT && occasionChanged && occasion.isPast(today)) {
            throw ApiException.of(ProblemCode.OCCASION_IN_PAST);
        }
        gifts.update(id, fields.content(), givenDate, reaction);
        gifts.replaceTags(id, fields.tagIds());
        return get(accountId, id);
    }

    /**
     * Löscht den Eintrag samt Aufgaben und entfernt ihn vorher aus allen Teilen-Links (Vertrag deleteGift). 404, wenn
     * es ihn in diesem Konto nicht gibt. Die Datei seines Bildes wird gelöscht, sobald die Transaktion abgeschlossen
     * ist.
     *
     * <p>Zuerst wird der Eintrag gesperrt: Ein Teilen-Link, der gerade mit ihm angelegt wird, ist dann fertig
     * gespeichert und wird hier mit aufgeräumt.
     */
    @Transactional
    public void delete(UUID accountId, UUID id) {
        GiftRepository.Row row = lock(accountId, id);
        shares.removeGift(accountId, id);
        gifts.delete(accountId, id);
        if (row.imageId() != null) {
            images.deleteAfterCommit(accountId, List.of(row.imageId()));
        }
    }

    // ---------------------------------------------------------------- Bild

    /** Die Kennung des Bildes eines Eintrags; leer, wenn es den Eintrag in diesem Konto nicht gibt oder er kein Bild hat. */
    @Transactional(readOnly = true)
    public Optional<UUID> imageId(UUID accountId, UUID id) {
        return gifts.find(accountId, id).map(GiftRepository.Row::imageId);
    }

    /** Je Eintrag des Kontos mit Bild die Kennung des Bildes (für die Bildkopien eines Teilen-Links). */
    @Transactional(readOnly = true)
    public Map<UUID, UUID> imageIds(UUID accountId) {
        return gifts.imageIdsByGift(accountId);
    }

    /**
     * Setzt das Bild des Eintrags auf {@code imageId}; {@code null} entfernt es. Die Datei des neuen Bildes liegt
     * schon in der Ablage ({@link GiftImageService}). Die Datei des bisherigen Bildes wird gelöscht, sobald die
     * Transaktion abgeschlossen ist. 404, wenn es den Eintrag in diesem Konto nicht gibt.
     */
    @Transactional
    public Gift replaceImage(UUID accountId, UUID id, UUID imageId) {
        GiftRepository.Row row = lock(accountId, id);
        gifts.setImage(id, imageId);
        if (row.imageId() != null) {
            images.deleteAfterCommit(accountId, List.of(row.imageId()));
        }
        return get(accountId, id);
    }

    // ---------------------------------------------------------------- Status wechseln

    /** Idee → Geschenk für einen Anlass (E9.1); die Aufgaben bleiben, der Status folgt aus ihnen. */
    @Transactional
    public Gift convert(UUID accountId, UUID id, JsonNode body) {
        GiftRepository.Row row = lock(accountId, id);
        JsonInput input = new JsonInput(body);
        input.require("occasionId");
        Occasion occasion = occasion(input, accountId);
        input.throwIfAny();

        if (row.phase() != Phase.IDEA) {
            throw ApiException.of(ProblemCode.INVALID_TRANSITION);
        }
        requireBirthday(occasion, row.personBirthday());
        if (occasion.isPast(LocalDate.now(clock))) {
            throw ApiException.of(ProblemCode.OCCASION_IN_PAST);
        }
        gifts.convert(id, occasion.id());
        return get(accountId, id);
    }

    /**
     * → vergangenes Geschenk (E2.2), aus jedem offenen Status. Eine Idee bekommt den Anlass aus der Anfrage oder
     * behält ihr „geplant für“; ein Geschenk behält seinen Anlass, {@code occasionId} in der Anfrage zählt dann nicht.
     * Die Aufgaben bleiben unverändert.
     */
    @Transactional
    public Gift give(UUID accountId, UUID id, JsonNode body) {
        GiftRepository.Row row = lock(accountId, id);
        JsonInput input = new JsonInput(body);
        input.require("givenDate");
        LocalDate givenDate = givenDate(input);
        Integer reaction = input.integer("reaction", 1, 5);
        Occasion requested = null;
        if (row.phase() == Phase.IDEA) {
            requested = occasion(input, accountId);
        } else {
            // nur das Format prüfen; der Wert wird nicht verwendet
            input.uuid("occasionId");
        }
        input.throwIfAny();

        if (row.phase() == Phase.GIVEN) {
            throw ApiException.of(ProblemCode.INVALID_TRANSITION);
        }
        Occasion occasion = requested != null ? requested : row.occasion();
        gifts.give(id, givenDate, reaction, occasion == null ? null : occasion.id());
        return get(accountId, id);
    }

    /**
     * Geschenk → Idee (E9.2): Der Anlass wird gelöst, erledigte Aufgaben werden wieder offen, ohne Aufgabe entsteht
     * „Besorgen“.
     */
    @Transactional
    public Gift revert(UUID accountId, UUID id) {
        GiftRepository.Row row = lock(accountId, id);
        if (row.phase() != Phase.GIFT) {
            throw ApiException.of(ProblemCode.INVALID_TRANSITION);
        }
        gifts.revertToIdea(id);
        return get(accountId, id);
    }

    // ---------------------------------------------------------------- für die Aufgaben

    /** Den Eintrag des Kontos sperren; 404, wenn es ihn dort nicht gibt. */
    GiftRepository.Row lock(UUID accountId, UUID id) {
        return gifts.lock(accountId, id).orElseThrow(GiftService::notFound);
    }

    // ---------------------------------------------------------------- Prüfungen

    /**
     * Felder, die beim Anlegen und Ändern gleich geprüft werden: Titel, Beschreibung, Link, Anlass und Tags.
     *
     * @param occasion der Anlass zu {@code occasionId} oder {@code null}
     * @param content bereinigte Werte zum Speichern
     * @param tagIds die gültigen Tags; leer, wenn die Eingabe keine nennt
     */
    private record Fields(Occasion occasion, GiftRepository.Content content, List<UUID> tagIds) {}

    private Fields fields(JsonInput input, UUID accountId) {
        String title = input.text("title", 200, true, false);
        String description = input.text("description", 2000, false, true);
        String url = input.text("url", 2000, false, false);
        if (url != null && !url.startsWith("http://") && !url.startsWith("https://")) {
            input.error("url", FieldErrorCode.INVALID_URL);
        }
        Occasion occasion = occasion(input, accountId);
        // Jeder Tag höchstens einmal und nur Tags, die es gibt (E12.3). Fehlt die Liste beim Anlegen, hat der
        // Eintrag keine Tags.
        List<UUID> tagIds = input.uuids("tagIds", tags.findAllIds()::contains);
        return new Fields(
                occasion,
                new GiftRepository.Content(title, description, url, occasion == null ? null : occasion.id()),
                tagIds == null ? List.of() : tagIds);
    }

    /**
     * Der Anlass zu {@code occasionId}; {@code UNKNOWN_REFERENCE}, wenn er nicht zum Konto gehört. Er bleibt bis zum
     * Ende der Transaktion gesperrt, damit er nicht gelöscht wird, während ein Eintrag auf ihn gelegt wird.
     */
    private Occasion occasion(JsonInput input, UUID accountId) {
        UUID occasionId = input.uuid("occasionId");
        if (occasionId == null) {
            return null;
        }
        Occasion occasion = occasions.lockShared(accountId, occasionId).orElse(null);
        if (occasion == null) {
            input.error("occasionId", FieldErrorCode.UNKNOWN_REFERENCE);
        }
        return occasion;
    }

    /** {@code givenDate} höchstens heute (Europe/Vienna). */
    private LocalDate givenDate(JsonInput input) {
        LocalDate givenDate = input.date("givenDate");
        if (givenDate != null && givenDate.isAfter(LocalDate.now(clock))) {
            input.error("givenDate", FieldErrorCode.DATE_IN_FUTURE);
            return null;
        }
        return givenDate;
    }

    /** Für den Anlass Geburtstag braucht die Person einen Geburtstag (nicht bei vergangenen Geschenken). */
    private static void requireBirthday(Occasion occasion, Birthday birthday) {
        if (occasion != null && occasion.kind() == OccasionKind.BIRTHDAY && birthday == null) {
            throw ApiException.of(ProblemCode.NO_BIRTHDAY);
        }
    }

    private static ApiException notFound() {
        return ApiException.of(ProblemCode.NOT_FOUND);
    }

    /** Reihenfolge der Liste (Vertrag listGifts). */
    private static Comparator<Gift> listOrder() {
        Collator german = Collator.getInstance(Locale.GERMAN);
        german.setStrength(Collator.PRIMARY);
        Comparator<Gift> byDate = (a, b) -> {
            if (a.status() == GiftStatus.GIVEN) {
                // vergangene: neueste zuerst
                return b.givenDate().compareTo(a.givenDate());
            }
            return Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()).compare(a.plannedDate(), b.plannedDate());
        };
        return Comparator.comparingInt(GiftService::group)
                .thenComparing(byDate)
                .thenComparing(Gift::title, german)
                .thenComparing(Gift::id);
    }

    /** 0 = offen mit Termin, 1 = offen ohne Termin, 2 = vergangen. */
    private static int group(Gift gift) {
        if (gift.status() == GiftStatus.GIVEN) {
            return 2;
        }
        return gift.plannedDate() == null ? 1 : 0;
    }
}
