// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import java.util.List;

/**
 * Antwort mit einer Liste: Listen kommen laut {@code openapi.yaml} immer als {@code { "items": [...] }}, nie als
 * nacktes Array, damit sich später weitere Angaben ergänzen lassen.
 *
 * @param items die Einträge
 * @param <T> Art der Einträge
 */
public record Items<T>(List<T> items) {

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    public Items {
        items = List.copyOf(items);
    }
}
