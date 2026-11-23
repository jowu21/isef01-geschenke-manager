// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import java.util.UUID;

/**
 * Ein Anlass eines Kontos, wie er in der Tabelle {@code occasion} steht.
 *
 * @param id Kennung des Anlasses; jedes Konto hat eigene
 * @param kind Art des Anlasses
 */
public record Occasion(UUID id, OccasionKind kind) {}
