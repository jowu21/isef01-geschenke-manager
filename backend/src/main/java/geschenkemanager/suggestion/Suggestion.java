// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

/**
 * Ein Vorschlag für eine Geschenkidee (Schema {@code Suggestion} in {@code openapi.yaml}).
 *
 * @param key stabiler Schlüssel aus dem Katalog; damit übernimmt das Frontend den Vorschlag
 * @param title Titel der Idee
 * @param reason Begründung (E12.8), z. B. „weil: Konzertkarten“ oder „weil: Interesse Musik“
 */
public record Suggestion(String key, String title, String reason) {}
