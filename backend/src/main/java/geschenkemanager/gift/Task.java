// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import java.util.UUID;

/**
 * Eine Aufgabe an einem Eintrag (Schema {@code Task} in {@code openapi.yaml}, E4.2).
 *
 * @param id Kennung
 * @param text Text
 * @param done erledigt
 */
public record Task(UUID id, String text, boolean done) {

    /** Text der Aufgabe, die jede Idee mindestens hat (ENT-01). */
    static final String DEFAULT_TEXT = "Besorgen";
}
