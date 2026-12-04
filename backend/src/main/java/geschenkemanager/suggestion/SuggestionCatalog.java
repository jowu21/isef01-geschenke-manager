// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import java.util.List;
import java.util.Optional;

/**
 * Der Ideenkatalog: die feste Themen- und Ideenliste im Code, aus der die Vorschläge kommen (E12.1, ENT-05; ohne KI,
 * ohne Oberfläche zum Pflegen).
 *
 * <p>Regeln für den Katalog, falls er erweitert wird:
 *
 * <ul>
 *   <li>Je Interessen-Tag (E12.3) genau ein Thema mit demselben Namen. Über den Namen findet der
 *       {@link SuggestionService} den Tag zum Thema.
 *   <li><b>Stichwörter</b> sind Wortstämme in Kleinbuchstaben. Ein Eintrag trifft das Thema, wenn ein Stichwort
 *       irgendwo in Titel oder Beschreibung steht, auch mitten im Wort („Laufschuhe“ enthält {@code laufschuh}). Kurze
 *       Stämme treffen deshalb leicht fremde Wörter und fehlen hier absichtlich: {@code back} (Backup), {@code lauf}
 *       (Auflaufform), {@code pasta} (Zahnpasta), {@code messer} (Durchmesser), {@code lese} (Spätlese),
 *       {@code tablet} (Tabletten), {@code album} (Fotoalbum), {@code rad} (Radio), {@code band} (Armband). Bekannt und
 *       hingenommen: {@code sport} trifft auch „Transport“, {@code kabel} auch „Vokabel“, {@code buch} auch „Kochbuch“.
 *   <li>Der <b>Schlüssel</b> einer Idee ist {@code thema-kurzname}: klein, nur a–z, 0–9 und Bindestrich, ohne Umlaute.
 *       Er bleibt für immer gleich, denn das Frontend schickt ihn beim Übernehmen zurück.
 *   <li>Der <b>Titel</b> wird beim Übernehmen unverändert zum Titel der Idee. Titel sind im ganzen Katalog eindeutig.
 *   <li>Die Reihenfolge der Themen und der Ideen darin zählt: Bei gleichen Punkten entscheidet sie, was vorne steht.
 * </ul>
 */
public final class SuggestionCatalog {

    /**
     * Ein Thema.
     *
     * @param name Name, derselbe wie der des Interessen-Tags
     * @param keywords Stichwörter in Kleinbuchstaben
     * @param ideas die Ideen des Themas in fester Reihenfolge
     */
    public record Theme(String name, List<String> keywords, List<Idea> ideas) {

        /** Kopiert die Listen, damit sie nachträglich nicht mehr verändert werden können. */
        public Theme {
            keywords = List.copyOf(keywords);
            ideas = List.copyOf(ideas);
        }
    }

    /**
     * Eine Idee aus dem Katalog.
     *
     * @param key stabiler Schlüssel, z. B. {@code kochen-gewuerzset}
     * @param title Titel, z. B. „Gewürzset“
     */
    public record Idea(String key, String title) {}

    /** Alle Themen in fester Reihenfolge. */
    static final List<Theme> THEMES = List.of(
            new Theme(
                    "Kochen",
                    List.of(
                            "koch",
                            "backen",
                            "gebäck",
                            "küche",
                            "rezept",
                            "gewürz",
                            "grill",
                            "pfanne",
                            "kaffee",
                            "espresso",
                            "nudel",
                            "brot"),
                    List.of(
                            new Idea("kochen-gewuerzset", "Gewürzset"),
                            new Idea("kochen-kochkurs", "Kochkurs"),
                            new Idea("kochen-backbuch", "Backbuch"),
                            new Idea("kochen-kochschuerze", "Kochschürze"),
                            new Idea("kochen-messerschaerfer", "Messerschärfer"),
                            new Idea("kochen-pastamaschine", "Pastamaschine"),
                            new Idea("kochen-grillbesteck", "Grillbesteck"),
                            new Idea("kochen-espressokanne", "Espressokanne"),
                            new Idea("kochen-kraeutergarten", "Kräutergarten für die Fensterbank"))),
            new Theme(
                    "Lesen",
                    List.of(
                            "buch",
                            "büch",
                            "krimi",
                            "lesen",
                            "leser",
                            "lektüre",
                            "gedicht",
                            "comic",
                            "zeitschrift",
                            "novelle"),
                    List.of(
                            new Idea("lesen-leselampe", "Leselampe zum Anklemmen"),
                            new Idea("lesen-lesezeichen", "Lesezeichen aus Leder"),
                            new Idea("lesen-buchgutschein", "Buchgutschein"),
                            new Idea("lesen-ebook-reader", "E-Book-Reader"),
                            new Idea("lesen-zeitschriften-abo", "Zeitschriften-Abo"),
                            new Idea("lesen-buchstuetzen", "Buchstützen"),
                            new Idea("lesen-krimi-paket", "Krimi-Paket"),
                            new Idea("lesen-hoerbuch-abo", "Hörbuch-Abo"))),
            new Theme(
                    "Sport",
                    List.of(
                            "sport",
                            "laufschuh",
                            "laufen",
                            "jogg",
                            "fitness",
                            "yoga",
                            "fahrrad",
                            "fußball",
                            "fussball",
                            "tennis",
                            "wander",
                            "schwimm"),
                    List.of(
                            new Idea("sport-trinkflasche", "Sport-Trinkflasche"),
                            new Idea("sport-yogamatte", "Yogamatte"),
                            new Idea("sport-springseil", "Springseil"),
                            new Idea("sport-laufguertel", "Laufgürtel"),
                            new Idea("sport-fahrradlicht", "Fahrradlicht-Set"),
                            new Idea("sport-faszienrolle", "Faszienrolle"),
                            new Idea("sport-sporttasche", "Sporttasche"),
                            new Idea("sport-kletterkurs", "Schnupperkurs Klettern"))),
            new Theme(
                    "Technik",
                    List.of(
                            "technik",
                            "handy",
                            "smartphone",
                            "computer",
                            "laptop",
                            "ipad",
                            "kabel",
                            "akku",
                            "gadget",
                            "konsole",
                            "drohne"),
                    List.of(
                            new Idea("technik-powerbank", "Powerbank"),
                            new Idea("technik-ladestation", "Ladestation für mehrere Geräte"),
                            new Idea("technik-schluesselfinder", "Schlüsselfinder mit Bluetooth"),
                            new Idea("technik-usb-stick", "USB-Stick"),
                            new Idea("technik-handyhalterung", "Handyhalterung fürs Auto"),
                            new Idea("technik-smarte-steckdose", "Smarte Steckdose"),
                            new Idea("technik-kabelorganizer", "Kabel-Organizer"),
                            new Idea("technik-led-streifen", "LED-Lichtstreifen"))),
            new Theme(
                    "Musik",
                    List.of(
                            "musik",
                            "konzert",
                            "song",
                            "gitarre",
                            "klavier",
                            "musikalbum",
                            "vinyl",
                            "schallplatte",
                            "kopfhörer",
                            "lautsprecher",
                            "festival"),
                    List.of(
                            new Idea("musik-konzertgutschein", "Konzertgutschein"),
                            new Idea("musik-bluetooth-lautsprecher", "Bluetooth-Lautsprecher"),
                            new Idea("musik-kopfhoerer", "Kopfhörer"),
                            new Idea("musik-schallplatte", "Schallplatte"),
                            new Idea("musik-plattenreinigung", "Reinigungsset für Schallplatten"),
                            new Idea("musik-gitarrensaiten", "Gitarrensaiten"),
                            new Idea("musik-notenstaender", "Notenständer"),
                            new Idea("musik-streaming-gutschein", "Musik-Streaming-Gutschein"))));

    private SuggestionCatalog() {}

    /** Die Idee mit genau diesem Schlüssel (Groß- und Kleinschreibung zählt); leer, wenn es sie nicht gibt. */
    static Optional<Idea> find(String key) {
        return THEMES.stream()
                .flatMap(theme -> theme.ideas().stream())
                .filter(idea -> idea.key().equals(key))
                .findFirst();
    }
}
