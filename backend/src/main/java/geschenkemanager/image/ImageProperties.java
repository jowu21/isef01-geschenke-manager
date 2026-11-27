// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Einstellungen für die Bilder: {@code geschenke.images.dir} ist das Verzeichnis, in dem die Bilddateien liegen (ENT-06:
 * auf der Platte des Servers, im Container ein Docker-Volume).
 *
 * @param dir Bildverzeichnis; ein relativer Pfad gilt ab dem Arbeitsverzeichnis der Anwendung
 */
@ConfigurationProperties("geschenke.images")
public record ImageProperties(Path dir) {

    /** Macht aus dem Pfad einen absoluten; ohne Einstellung startet die Anwendung nicht. */
    public ImageProperties {
        if (dir == null) {
            throw new IllegalArgumentException("geschenke.images.dir fehlt");
        }
        dir = dir.toAbsolutePath().normalize();
    }
}
