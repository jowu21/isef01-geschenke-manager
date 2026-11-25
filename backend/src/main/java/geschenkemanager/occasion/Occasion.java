// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.util.UUID;

/**
 * Ein Anlass eines Kontos. Feste Anlässe bekommen Name und Wiederholung aus dem Code ({@link OccasionKind}), eigene
 * aus der Tabelle {@code occasion}.
 *
 * @param id Kennung des Anlasses; jedes Konto hat eigene
 * @param kind Art des Anlasses
 * @param name Name für die Anzeige
 * @param date eigenes Datum; bei den festen Anlässen {@code null}
 * @param recurrence Wiederholung; die festen Anlässe sind jährlich
 */
public record Occasion(UUID id, OccasionKind kind, String name, LocalDate date, Recurrence recurrence) {

    private static final MonthDay CHRISTMAS_EVE = MonthDay.of(Month.DECEMBER, 24);

    /**
     * Anlass aus den Spalten der Tabelle {@code occasion}; bei festen Anlässen sind {@code name}, {@code date} und
     * {@code recurrence} dort leer.
     */
    public static Occasion fromColumns(UUID id, String kind, String name, LocalDate date, String recurrence) {
        OccasionKind occasionKind = OccasionKind.valueOf(kind);
        if (occasionKind.isFixed()) {
            return new Occasion(id, occasionKind, occasionKind.fixedName(), null, Recurrence.YEARLY);
        }
        return new Occasion(id, occasionKind, name, date, Recurrence.valueOf(recurrence));
    }

    /**
     * Nächstes Vorkommen ab heute (heute zählt mit). {@code null} beim Geburtstag, weil das Datum von der Person
     * abhängt, und bei einem einmaligen Anlass, der vorbei ist.
     */
    public LocalDate nextDate(LocalDate today) {
        return switch (kind) {
            case BIRTHDAY -> null;
            case CHRISTMAS -> nextYearly(CHRISTMAS_EVE, today);
            case CUSTOM ->
                recurrence == Recurrence.ONCE ? (isPast(today) ? null : date) : nextYearly(MonthDay.from(date), today);
        };
    }

    /** Ein einmaliger Anlass, dessen Datum vor heute liegt. */
    public boolean isPast(LocalDate today) {
        return recurrence == Recurrence.ONCE && date.isBefore(today);
    }

    /**
     * Nächster Tag mit diesem Monat und Tag ab heute (heute zählt mit). Der 29.02. gilt in Jahren ohne Schalttag am
     * 28.02., wie beim Geburtstag.
     */
    private static LocalDate nextYearly(MonthDay monthDay, LocalDate today) {
        // atYear macht aus dem 29.02. in einem Jahr ohne Schalttag den 28.02.
        LocalDate thisYear = monthDay.atYear(today.getYear());
        return thisYear.isBefore(today) ? monthDay.atYear(today.getYear() + 1) : thisYear;
    }
}
