// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Einstieg in das Backend des Geschenke-Managers: eine reine REST-API nach {@code docs/api/openapi.yaml}.
 *
 * <p>Die Unterpakete sind nach Fachlichkeit geschnitten; was für alle gilt (Uhr, Adressen, Fehlerformat), liegt in
 * {@code common}.
 *
 * <p>Abgeschaltet ist der Standardbenutzer mit Zufallspasswort, den Spring Security sonst anlegt: Die Konten kommen
 * aus den Einstellungen und stehen in der Datenbank.
 *
 * <p>Eingeschaltet sind zeitgesteuerte Läufe ({@code @Scheduled}). Davon gibt es einen: den täglichen Erzeugungslauf der
 * Benachrichtigungen.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@EnableScheduling
public class GeschenkeManagerApplication {

    /**
     * Startet die Anwendung.
     *
     * @param args Argumente der Kommandozeile, werden an Spring Boot weitergegeben
     */
    public static void main(String[] args) {
        SpringApplication.run(GeschenkeManagerApplication.class, args);
    }
}
