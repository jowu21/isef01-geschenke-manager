// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Die Uhr der Anwendung.
 *
 * <p>„Heute“ richtet sich nach dem Datum in Österreich, nicht nach der Zeitzone des Rechners oder des Browsers
 * ({@code docs/api/README.md}). Deshalb fragt kein Code die Systemzeit direkt ab ({@code LocalDate.now()}), sondern
 * lässt sich diese {@link Clock} geben und schreibt {@code LocalDate.now(clock)}. Tests ersetzen sie durch eine
 * stellbare Uhr und können so Geburtstage, Jahreswechsel und den 29.02. wiederholbar prüfen (QZ-17).
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfiguration {

    /** Zeitzone, nach der sich „heute“ richtet. */
    private static final ZoneId ZONE = ZoneId.of("Europe/Vienna");

    @Bean
    Clock clock() {
        return Clock.system(ZONE);
    }
}
