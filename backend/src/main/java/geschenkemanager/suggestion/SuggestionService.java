// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import geschenkemanager.common.FieldErrorCode;
import geschenkemanager.common.JsonInput;
import geschenkemanager.gift.Gift;
import geschenkemanager.gift.GiftService;
import geschenkemanager.person.Person;
import geschenkemanager.person.PersonService;
import geschenkemanager.suggestion.SuggestionCatalog.Idea;
import geschenkemanager.suggestion.SuggestionCatalog.Theme;
import geschenkemanager.tag.Tag;
import geschenkemanager.tag.TagRepository;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Vorschläge für Geschenkideen einer Person erzeugen und übernehmen (E12.1, E12.2, ENT-05). Nach festen Regeln aus dem
 * {@link SuggestionCatalog}, ohne KI. Gespeichert wird nichts: Die Vorschläge werden bei jedem Abruf neu berechnet.
 *
 * <p>So entsteht die Liste:
 *
 * <ol>
 *   <li>Je Thema werden die Punkte gezählt ({@link SuggestionScores}): für jeden Eintrag der Person, der das Thema
 *       trifft, und für ihren Interessen-Tag. Ein Eintrag trifft ein Thema, wenn ein Stichwort des Themas in Titel
 *       oder Beschreibung vorkommt oder der Eintrag den Tag des Themas trägt. Er zählt je Thema nur einmal.
 *   <li>Themen ohne Punkte fallen weg. Die Ideen der übrigen Themen sind die Kandidaten.
 *   <li>Ideen, deren Titel die Person schon als Eintrag hat (egal in welchem Status), fallen weg (E12.9).
 *   <li>Sortiert wird nach den Punkten des Themas. Bei gleichen Punkten kommt zuerst die erste Idee jedes Themas, dann
 *       die zweite usw., in der Reihenfolge des Katalogs. Gleiche Daten ergeben so immer dieselbe Liste.
 *   <li>Die ersten {@value #MAX_SUGGESTIONS} sind das Ergebnis.
 * </ol>
 */
@Service
public class SuggestionService {

    /** So viele Vorschläge höchstens. */
    static final int MAX_SUGGESTIONS = 10;

    private final PersonService persons;
    private final GiftService gifts;
    private final TagRepository tags;

    SuggestionService(PersonService persons, GiftService gifts, TagRepository tags) {
        this.persons = persons;
        this.gifts = gifts;
        this.tags = tags;
    }

    // ---------------------------------------------------------------- erzeugen

    /** Die besten Vorschläge für die Person; 404, wenn es sie in diesem Konto nicht gibt. */
    @Transactional(readOnly = true)
    public List<Suggestion> list(UUID accountId, UUID personId) {
        Person person = persons.get(accountId, personId);
        List<Gift> entries = gifts.list(accountId, personId.toString());
        Map<String, UUID> tagIdByName = new HashMap<>();
        for (Tag tag : tags.findAll()) {
            tagIdByName.put(tag.name(), tag.id());
        }
        Set<String> ownTitles = titles(entries);

        List<Candidate> candidates = new ArrayList<>();
        for (int themeIndex = 0; themeIndex < SuggestionCatalog.THEMES.size(); themeIndex++) {
            Theme theme = SuggestionCatalog.THEMES.get(themeIndex);
            Rating rating = rate(theme, tagIdByName.get(theme.name()), person, entries);
            if (rating.score() <= 0) {
                continue;
            }
            for (int ideaIndex = 0; ideaIndex < theme.ideas().size(); ideaIndex++) {
                Idea idea = theme.ideas().get(ideaIndex);
                if (!ownTitles.contains(normalize(idea.title()))) {
                    candidates.add(new Candidate(idea, rating, ideaIndex, themeIndex));
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(
                        (Candidate candidate) -> candidate.rating().score())
                .reversed()
                .thenComparingInt(Candidate::ideaIndex)
                .thenComparingInt(Candidate::themeIndex));
        return candidates.stream()
                .limit(MAX_SUGGESTIONS)
                .map(candidate -> new Suggestion(
                        candidate.idea().key(),
                        candidate.idea().title(),
                        candidate.rating().reason()))
                .toList();
    }

    /**
     * Bewertung eines Themas für eine Person.
     *
     * @param score Summe der Punkte; 0 heißt: keine Vorschläge aus diesem Thema
     * @param reason Begründung für alle Vorschläge des Themas (E12.8)
     */
    private record Rating(double score, String reason) {}

    /**
     * Eine Idee, die vorgeschlagen werden könnte.
     *
     * @param idea die Idee aus dem Katalog
     * @param rating Bewertung ihres Themas
     * @param ideaIndex Platz der Idee in ihrem Thema, ab 0
     * @param themeIndex Platz des Themas im Katalog, ab 0
     */
    private record Candidate(Idea idea, Rating rating, int ideaIndex, int themeIndex) {}

    /**
     * Zählt die Punkte des Themas und bestimmt die Begründung: „weil: {Titel}“ mit dem Eintrag, der die meisten Punkte
     * beiträgt (bei Gleichstand der neueste), sonst „weil: Interesse {Tag}“, wenn nur der Interessen-Tag der Person
     * zählt.
     *
     * @param tagId der Tag mit dem Namen des Themas; {@code null}, wenn es dazu keinen gibt
     */
    private static Rating rate(Theme theme, UUID tagId, Person person, List<Gift> entries) {
        List<Hit> hits = new ArrayList<>();
        for (Gift entry : entries) {
            if (matches(theme, tagId, entry)) {
                hits.add(new Hit(entry, SuggestionScores.ofEntry(entry.status(), entry.reaction())));
            }
        }
        double score = hits.stream().mapToDouble(Hit::points).sum();
        boolean interest = tagId != null && person.tagIds().contains(tagId);
        if (interest) {
            score += SuggestionScores.INTEREST_TAG;
        }
        // Ein Eintrag ohne Punkte (Reaktion 1) begründet nichts.
        Optional<Hit> strongest = hits.stream().filter(hit -> hit.points() > 0).min(STRONGEST_FIRST);
        if (strongest.isPresent()) {
            return new Rating(score, "weil: " + strongest.get().entry().title());
        }
        return new Rating(score, interest ? "weil: Interesse " + theme.name() : null);
    }

    /**
     * Ein Eintrag, der ein Thema trifft.
     *
     * @param entry der Eintrag
     * @param points seine Punkte laut {@link SuggestionScores}
     */
    private record Hit(Gift entry, double points) {}

    /**
     * Der Eintrag mit den meisten Punkten zuerst, bei gleichen Punkten der neueste. Bei gleichem Zeitpunkt entscheiden
     * Titel und Kennung, damit das Ergebnis feststeht.
     */
    private static final Comparator<Hit> STRONGEST_FIRST = Comparator.comparingDouble(Hit::points)
            .reversed()
            .thenComparing(Hit::entry, Comparator.comparing(Gift::createdAt).reversed())
            .thenComparing(Hit::entry, Comparator.comparing(Gift::title).thenComparing(Gift::id));

    /** Ob der Eintrag das Thema trifft: Stichwort in Titel oder Beschreibung, oder der Tag des Themas am Eintrag. */
    private static boolean matches(Theme theme, UUID tagId, Gift entry) {
        if (tagId != null && entry.tagIds().contains(tagId)) {
            return true;
        }
        String text = normalize(entry.title() + " " + (entry.description() == null ? "" : entry.description()));
        return theme.keywords().stream().anyMatch(text::contains);
    }

    // ---------------------------------------------------------------- übernehmen

    /**
     * Legt die genannten Ideen aus dem Katalog als Geschenkideen der Person an, je mit der Aufgabe „Besorgen“
     * (E12.2). Jeder Schlüssel aus dem Katalog geht, auch wenn er gerade nicht vorgeschlagen wird. Eine Idee, deren
     * Titel die Person schon als Eintrag hat, wird übersprungen. Alles in einer Transaktion: ganz oder gar nicht.
     *
     * <p>Zuerst wird die Person gesperrt, erst danach werden ihre vorhandenen Titel gelesen. Kommt dieselbe Anfrage
     * zweimal fast gleichzeitig (Doppelklick), wartet die zweite an der Sperre, sieht dann die Ideen der ersten und
     * überspringt sie. Ohne die Sperre läsen beide die Titel, bevor eine gespeichert hat, und legten alles doppelt an.
     * Die Reihenfolge der Sperren ist wie überall: erst die Person, dann Einträge.
     *
     * <p>Geprüft wird in der Reihenfolge 404 (Person) → 400 (Eingabe): {@code keys} fehlt oder ist leer →
     * {@code REQUIRED}, derselbe Schlüssel zweimal → {@code DUPLICATE}, kein Schlüssel aus dem Katalog →
     * {@code UNKNOWN_REFERENCE}, je mit Index.
     *
     * @return die neu angelegten Ideen, in der Reihenfolge der Schlüssel
     */
    @Transactional
    public List<Gift> accept(UUID accountId, UUID personId, JsonNode body) {
        persons.lock(accountId, personId);
        JsonInput input = new JsonInput(body);
        input.require("keys");
        List<String> keys =
                input.strings("keys", key -> SuggestionCatalog.find(key).isPresent());
        if (body.path("keys").isArray() && body.path("keys").isEmpty()) {
            // eine leere Liste nennt nichts, wie ein fehlender Wert
            input.error("keys", FieldErrorCode.REQUIRED);
        }
        input.throwIfAny();

        Set<String> ownTitles = titles(gifts.list(accountId, personId.toString()));
        List<Gift> created = new ArrayList<>();
        for (String key : keys) {
            String title = SuggestionCatalog.find(key).orElseThrow().title();
            if (ownTitles.add(normalize(title))) {
                created.add(gifts.createIdea(accountId, personId, title));
            }
        }
        return created;
    }

    // ---------------------------------------------------------------- Vergleich von Texten

    /** Die Titel der Einträge in der Form für den Vergleich. */
    private static Set<String> titles(List<Gift> entries) {
        Set<String> titles = new HashSet<>();
        for (Gift entry : entries) {
            titles.add(normalize(entry.title()));
        }
        return titles;
    }

    /**
     * Bringt einen Text in die Form, in der verglichen wird: ohne Leerzeichen am Rand und in Kleinbuchstaben, damit
     * „GEWÜRZSET“ und „Gewürzset“ gleich sind. Das geschieht hier in Java und nicht in der Datenbank: Dort hängt von
     * ihrer Einstellung ab, ob aus „Ü“ ein „ü“ wird.
     *
     * <p>{@code Normalizer} vereinheitlicht vorher die Schreibweise von Umlauten: Ein „ü“ kann als ein Zeichen oder
     * als „u“ mit angehängten Punkten gespeichert sein. Beides sieht gleich aus und soll gleich zählen.
     */
    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).strip().toLowerCase(Locale.ROOT);
    }
}
