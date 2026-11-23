// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import java.time.LocalDate;
import java.time.Month;

/** Die festen Anlässe (E3.1; {@code OccasionKind} in {@code openapi.yaml}). */
public enum OccasionKind {
    /** Geburtstag: Das Datum kommt je Person aus ihrem Geburtstag, der Anlass selbst hat keines. */
    BIRTHDAY("Geburtstag"),
    /** Weihnachten: jedes Jahr am 24.12. */
    CHRISTMAS("Weihnachten");

    private final String displayName;

    OccasionKind(String displayName) {
        this.displayName = displayName;
    }

    /** Name des Anlasses für die Anzeige. */
    public String displayName() {
        return displayName;
    }

    /**
     * Nächstes Vorkommen ab heute (heute zählt mit); {@code null} beim Geburtstag, weil das Datum von der Person
     * abhängt.
     */
    public LocalDate nextDate(LocalDate today) {
        if (this == BIRTHDAY) {
            return null;
        }
        LocalDate thisYear = LocalDate.of(today.getYear(), Month.DECEMBER, 24);
        return thisYear.isBefore(today) ? thisYear.plusYears(1) : thisYear;
    }
}
