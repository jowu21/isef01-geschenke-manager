// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Einstieg in das Backend des Geschenke-Managers: eine reine REST-API nach {@code docs/api/openapi.yaml}.
 *
 * <p>Die Unterpakete sind nach Fachlichkeit geschnitten; was für alle gilt (Uhr, Adressen, Fehlerformat), liegt in
 * {@code common}.
 */
@SpringBootApplication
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
