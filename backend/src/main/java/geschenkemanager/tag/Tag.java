// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.tag;

import java.util.UUID;

/**
 * Ein Tag (Schema {@code Tag} in {@code openapi.yaml}, E12.3), z. B. das Interesse „Kochen“. Tags sind für alle Konten
 * gleich und stehen fest in der Datenbank.
 *
 * @param id Kennung, auf jedem Rechner dieselbe
 * @param name Name, z. B. „Kochen“
 * @param group Gruppe, derzeit immer {@code interesse}
 */
public record Tag(UUID id, String name, String group) {}
