// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Stellbare Uhr für Tests: Datumsregeln (Geburtstage, Weihnachten ab 01.12., „höchstens heute“) lassen sich nur mit
 * einem festen „Heute“ wiederholbar prüfen (QZ-17). Zeitzone wie in der Anwendung: Europe/Vienna
 * ({@code docs/api/README.md}: „Heute“ richtet sich nach dem Datum des Servers in Österreich).
 *
 * <p>Ersetzt in den Tests die {@code Clock}-Bean der Anwendung. Die Zeit läuft nicht von selbst weiter; ein Test
 * stellt sie mit {@link #setToday(LocalDate)}, {@link #set(LocalDateTime)} oder {@link #setInstant(Instant)}. Vor
 * jedem Test setzt {@link ResetTestClock} sie auf {@link #DEFAULT} zurück.
 */
public final class TestClock extends Clock {

    /** Zeitzone der Anwendung. */
    public static final ZoneId VIENNA = ZoneId.of("Europe/Vienna");

    /** Standard vor jedem Test: Samstag, 21.11.2026, 12:00 Wiener Zeit. */
    public static final LocalDateTime DEFAULT = LocalDateTime.of(2026, 11, 21, 12, 0);

    private volatile Instant instant;

    public TestClock() {
        reset();
    }

    /** Zurück auf {@link #DEFAULT}. */
    public void reset() {
        set(DEFAULT);
    }

    /** Stellt die Uhr auf einen Zeitpunkt in Wiener Ortszeit. */
    public void set(LocalDateTime viennaLocalTime) {
        this.instant = viennaLocalTime.atZone(VIENNA).toInstant();
    }

    /** Stellt die Uhr auf 12:00 Wiener Zeit am angegebenen Tag. */
    public void setToday(LocalDate today) {
        set(LocalDateTime.of(today, LocalTime.NOON));
    }

    /** Stellt die Uhr auf einen absoluten Zeitpunkt (z. B. kurz vor Mitternacht UTC). */
    public void setInstant(Instant instant) {
        this.instant = instant;
    }

    @Override
    public ZoneId getZone() {
        return VIENNA;
    }

    /**
     * Gibt eine <b>eingefrorene</b> Uhr in der anderen Zone zurück: Sie zeigt den aktuellen Zeitpunkt dieser Testuhr
     * und folgt späterem Stellen nicht mehr. Die Anwendung soll ohnehin nur die eingespritzte Uhr selbst verwenden.
     */
    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
