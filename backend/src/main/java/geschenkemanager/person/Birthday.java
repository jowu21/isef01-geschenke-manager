// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import java.time.LocalDate;
import java.time.Year;

/**
 * Geburtstag einer Person (Schema {@code Birthday} in {@code openapi.yaml}): Tag und Monat, das Jahr darf fehlen
 * (ENT-02).
 *
 * @param day Tag im Monat
 * @param month Monat, 1 bis 12
 * @param year Geburtsjahr oder {@code null}
 */
public record Birthday(int day, int month, Integer year) {

    /**
     * Nächster Geburtstag ab heute; heute zählt mit. Wer am 29.02. geboren ist, feiert in einem Jahr ohne Schalttag
     * am 28.02. (Katalog, Auslegung zu E6).
     */
    public LocalDate next(LocalDate today) {
        LocalDate thisYear = inYear(today.getYear());
        return thisYear.isBefore(today) ? inYear(today.getYear() + 1) : thisYear;
    }

    /**
     * Alter am heutigen Tag; {@code null} ohne Geburtsjahr. Das Alter steigt an dem Tag, der in diesem Jahr als
     * Geburtstag gilt: für den 29.02. in einem Jahr ohne Schalttag also schon am 28.02.
     */
    public Integer age(LocalDate today) {
        if (year == null) {
            return null;
        }
        int years = today.getYear() - year;
        return today.isBefore(inYear(today.getYear())) ? years - 1 : years;
    }

    private LocalDate inYear(int inYear) {
        boolean leapDay = month == 2 && day == 29;
        return LocalDate.of(inYear, month, leapDay && !Year.isLeap(inYear) ? 28 : day);
    }
}
