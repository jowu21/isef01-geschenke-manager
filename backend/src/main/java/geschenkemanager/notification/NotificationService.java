// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import geschenkemanager.gift.Gift;
import geschenkemanager.gift.GiftService;
import geschenkemanager.notification.Notification.Entry;
import geschenkemanager.notification.Notification.GiftLine;
import geschenkemanager.occasion.Occasion;
import geschenkemanager.occasion.OccasionKind;
import geschenkemanager.occasion.OccasionRepository;
import geschenkemanager.person.Person;
import geschenkemanager.person.PersonService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Benachrichtigungen eines Kontos erzeugen, lesen und als gelesen markieren (E6, E7, ENT-04).
 *
 * <p><b>Erzeugen</b> ({@link #generate}) ist ein Abgleich: Aus Personen, Zuweisungen und dem heutigen Tag folgt, welche
 * Meldungen es gerade geben soll („fällig“). Was fehlt, wird angelegt. Was gespeichert, aber nicht mehr fällig ist,
 * wird gelöscht (Termin vorbei, Person abgewählt, Geburtstag geändert, neue Woche vor Weihnachten). Nach dem Abgleich
 * ist also genau das gespeichert, was sichtbar ist. Der Abgleich läuft täglich ({@link NotificationScheduler}) und vor
 * jedem Lesen. Mehrfach ausgeführt ändert er nichts mehr.
 *
 * <p><b>Lesen</b>: Gespeichert sind nur Art, Person, Termin, Tag des Entstehens und „gelesen“. Der Inhalt einer
 * Meldung (Personen, ihre Einträge, bester Stand) wird bei jedem Abruf aus dem aktuellen Stand berechnet.
 *
 * <p>„Heute“ kommt aus der Uhr der Anwendung (Europe/Vienna).
 */
@Service
public class NotificationService {

    /** So viele Tage vor dem Geburtstag entsteht die Meldung (E6.2). */
    static final int BIRTHDAY_DAYS_AHEAD = 30;

    /** Tage im Dezember, an denen eine neue Weihnachtsmeldung entsteht (E7.1). */
    static final List<Integer> CHRISTMAS_ISSUE_DAYS = List.of(1, 8, 15, 22);

    /** Heiligabend: Termin der Weihnachtsmeldungen und letzter Tag, an dem sie sichtbar sind. */
    static final int CHRISTMAS_EVE = 24;

    private final NotificationRepository notifications;
    private final PersonService persons;
    private final OccasionRepository occasions;
    private final GiftService gifts;
    private final Clock clock;

    NotificationService(
            NotificationRepository notifications,
            PersonService persons,
            OccasionRepository occasions,
            GiftService gifts,
            Clock clock) {
        this.notifications = notifications;
        this.persons = persons;
        this.occasions = occasions;
        this.gifts = gifts;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- erzeugen

    /**
     * Was eine fällige Meldung eindeutig macht, passend zu den Unique-Indizes der Tabelle: beim Geburtstag Person und
     * Termin, bei Weihnachten Termin und Stichtag.
     *
     * @param type Art
     * @param personId Person, nur beim Geburtstag
     * @param occasionDate Termin
     * @param issueDay Stichtag, nur bei Weihnachten
     */
    private record Key(NotificationType type, UUID personId, LocalDate occasionDate, LocalDate issueDay) {

        static Key of(NotificationRepository.Row row) {
            boolean christmas = row.type() == NotificationType.CHRISTMAS_WEEKLY;
            return new Key(row.type(), row.personId(), row.occasionDate(), christmas ? row.issuedOn() : null);
        }
    }

    /**
     * Gleicht die gespeicherten Meldungen des Kontos mit den heute fälligen ab: löscht, was nicht mehr gilt, und legt
     * an, was fehlt. Eine Meldung, die es schon gibt, bleibt unverändert (gleiche Kennung, gleicher Tag des
     * Entstehens, „gelesen“ bleibt).
     */
    @Transactional
    public void generate(UUID accountId) {
        // Zuerst die Personen sperren (Reihenfolge wie überall: Person zuerst). Bis zum Ende der Transaktion kann dann
        // keine davon gelöscht werden, während hier Meldungen für sie gelöscht und angelegt werden.
        notifications.lockPersons(accountId);
        LocalDate today = LocalDate.now(clock);
        List<Person> people = persons.list(accountId);
        List<Occasion> accountOccasions = occasions.findByAccount(accountId);

        // fällige Meldungen mit dem Tag, der als issuedOn gespeichert wird, falls sie neu entstehen
        Map<Key, LocalDate> due = new HashMap<>();
        addDueBirthdays(due, people, fixedOccasion(accountOccasions, OccasionKind.BIRTHDAY), today);
        addDueChristmas(due, people, fixedOccasion(accountOccasions, OccasionKind.CHRISTMAS), today);

        for (NotificationRepository.Row stored : notifications.findAll(accountId)) {
            // gibt es schon: aus der Liste nehmen. Sonst gilt sie nicht mehr: löschen.
            if (due.remove(Key.of(stored)) == null) {
                notifications.delete(accountId, stored.id());
            }
        }
        due.forEach((key, issuedOn) ->
                notifications.insertIfAbsent(accountId, key.type(), key.personId(), key.occasionDate(), issuedOn));
    }

    /**
     * Geburtstag (E6.2): eine Meldung je Person, die dem Anlass Geburtstag zugewiesen ist und deren nächster
     * Geburtstag höchstens 30 Tage entfernt ist. Der Geburtstag heute zählt mit. Entsteht sie neu, ist heute ihr
     * {@code issuedOn}.
     */
    private static void addDueBirthdays(
            Map<Key, LocalDate> due, List<Person> people, Occasion birthday, LocalDate today) {
        for (Person person : people) {
            if (person.birthday() == null || !person.occasionIds().contains(birthday.id())) {
                continue;
            }
            LocalDate next = person.birthday().next(today);
            if (ChronoUnit.DAYS.between(today, next) <= BIRTHDAY_DAYS_AHEAD) {
                due.put(new Key(NotificationType.BIRTHDAY, person.id(), next, null), today);
            }
        }
    }

    /**
     * Weihnachten (E7.1): vom 01. bis 24.12. genau eine Meldung, nämlich die des letzten Stichtags (01., 08., 15.,
     * 22.12.) bis heute. Ältere werden damit ungültig, und wer erst am 10.12. kommt, bekommt nur die vom 08.12.
     * (Nachholregel). {@code issuedOn} ist der Stichtag. Ohne zugewiesene Person gibt es keine Meldung.
     */
    private static void addDueChristmas(
            Map<Key, LocalDate> due, List<Person> people, Occasion christmas, LocalDate today) {
        boolean anyoneAssigned =
                people.stream().anyMatch(person -> person.occasionIds().contains(christmas.id()));
        if (!anyoneAssigned || today.getMonth() != Month.DECEMBER || today.getDayOfMonth() > CHRISTMAS_EVE) {
            return;
        }
        int issueDay = CHRISTMAS_ISSUE_DAYS.getFirst();
        for (int day : CHRISTMAS_ISSUE_DAYS) {
            if (day <= today.getDayOfMonth()) {
                issueDay = day;
            }
        }
        LocalDate issuedOn = today.withDayOfMonth(issueDay);
        LocalDate christmasEve = today.withDayOfMonth(CHRISTMAS_EVE);
        due.put(new Key(NotificationType.CHRISTMAS_WEEKLY, null, christmasEve, issuedOn), issuedOn);
    }

    // ---------------------------------------------------------------- lesen

    /**
     * Die sichtbaren Meldungen des Kontos, sortiert nach Termin (frühester zuerst), bei gleichem Termin die jüngere
     * zuerst. Vorher läuft der Abgleich, damit auch ohne den täglichen Lauf nichts fehlt.
     */
    @Transactional
    public List<Notification> list(UUID accountId) {
        generate(accountId);
        List<Person> people = persons.list(accountId);
        List<Occasion> accountOccasions = occasions.findByAccount(accountId);
        Occasion birthday = fixedOccasion(accountOccasions, OccasionKind.BIRTHDAY);
        Occasion christmas = fixedOccasion(accountOccasions, OccasionKind.CHRISTMAS);
        Map<UUID, List<Gift>> giftsByPerson = new HashMap<>();
        for (Gift gift : gifts.list(accountId, null)) {
            giftsByPerson
                    .computeIfAbsent(gift.personId(), id -> new ArrayList<>())
                    .add(gift);
        }

        List<Notification> result = new ArrayList<>();
        for (NotificationRepository.Row row : notifications.findAll(accountId)) {
            boolean forBirthday = row.type() == NotificationType.BIRTHDAY;
            Occasion occasion = forBirthday ? birthday : christmas;
            List<Entry> entries = new ArrayList<>();
            for (Person person : people) {
                boolean concerned = forBirthday
                        ? person.id().equals(row.personId())
                        : person.occasionIds().contains(christmas.id());
                if (!concerned || (forBirthday && person.birthday() == null)) {
                    continue;
                }
                // Vergangene Geschenke zählen nur, wenn sie nach dem vorherigen Vorkommen verschenkt wurden.
                LocalDate previous = forBirthday
                        ? person.birthday().previous(row.occasionDate())
                        : row.occasionDate().minusYears(1);
                entries.add(entry(person, occasion, previous, giftsByPerson.getOrDefault(person.id(), List.of())));
            }
            if (!entries.isEmpty()) {
                result.add(new Notification(
                        row.id(),
                        row.type(),
                        row.issuedOn(),
                        row.occasionDate(),
                        occasion.name(),
                        row.read(),
                        entries));
            }
        }
        result.sort(Comparator.comparing(Notification::occasionDate)
                .thenComparing(Notification::issuedOn, Comparator.reverseOrder())
                .thenComparing(Notification::id));
        return result;
    }

    /** Anzahl der sichtbaren, ungelesenen Meldungen. Läuft über {@link #list}, erzeugt also fällige Meldungen mit. */
    @Transactional
    public int unreadCount(UUID accountId) {
        return (int) list(accountId).stream()
                .filter(notification -> !notification.read())
                .count();
    }

    /**
     * Markiert eine Meldung als gelesen. Auch hier läuft zuerst der Abgleich: Eine Meldung, die nicht mehr sichtbar
     * ist, ist danach gelöscht und wird wie eine unbekannte oder fremde mit 404 beantwortet. Zweimal markieren ist
     * erlaubt.
     */
    @Transactional
    public void markRead(UUID accountId, UUID id) {
        generate(accountId);
        if (!notifications.markRead(accountId, id)) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
    }

    // ---------------------------------------------------------------- Inhalt einer Meldung

    /**
     * Zeile einer Person für ein Vorkommen eines Anlasses (Schemas {@code Notification} und {@code BestState}).
     *
     * <ul>
     *   <li>Ideen stehen immer in der Zeile. Für den besten Stand zählen sie nur ohne „geplant für“ oder wenn sie für
     *       diesen Anlass geplant sind.
     *   <li>Geschenke (in Arbeit, fertig) stehen in der Zeile und zählen, wenn sie für diesen Anlass sind.
     *   <li>Vergangene Geschenke stehen in der Zeile und zählen, wenn sie für diesen Anlass sind und nach dem
     *       vorherigen Vorkommen verschenkt wurden. Am Tag des vorherigen Vorkommens verschenkt gehört zum Vorjahr.
     * </ul>
     *
     * @param previous vorheriges Vorkommen des Anlasses für diese Person
     * @param personGifts alle Einträge der Person in der Reihenfolge von {@code GET /gifts}
     */
    private static Entry entry(Person person, Occasion occasion, LocalDate previous, List<Gift> personGifts) {
        BestState best = BestState.NONE;
        List<GiftLine> lines = new ArrayList<>();
        for (Gift gift : personGifts) {
            boolean forThisOccasion = occasion.id().equals(gift.occasionId());
            boolean listed;
            BestState state;
            switch (gift.status()) {
                case IDEA -> {
                    listed = true;
                    state = gift.occasionId() == null || forThisOccasion ? BestState.IDEA : BestState.NONE;
                }
                case IN_PROGRESS -> {
                    listed = forThisOccasion;
                    state = BestState.IN_PROGRESS;
                }
                case READY -> {
                    listed = forThisOccasion;
                    state = BestState.READY;
                }
                // bleibt nur GIVEN
                default -> {
                    listed = forThisOccasion && gift.givenDate().isAfter(previous);
                    state = BestState.GIVEN;
                }
            }
            if (listed) {
                lines.add(new GiftLine(gift.id(), gift.title(), gift.status(), gift.occasionName()));
                if (state.compareTo(best) > 0) {
                    best = state;
                }
            }
        }
        return new Entry(person.id(), person.name(), best, lines);
    }

    /** Der feste Anlass dieser Art. Jedes Konto hat Geburtstag und Weihnachten genau einmal (E3.1). */
    private static Occasion fixedOccasion(List<Occasion> accountOccasions, OccasionKind kind) {
        return accountOccasions.stream()
                .filter(occasion -> occasion.kind() == kind)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Fester Anlass fehlt: " + kind));
    }
}
