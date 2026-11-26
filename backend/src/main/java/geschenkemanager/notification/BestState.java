// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

/**
 * Weitester Stand einer Person für ein Vorkommen eines Anlasses ({@code BestState} in {@code openapi.yaml}). Die
 * Reihenfolge der Werte ist die Rangfolge: Ein späterer Wert ist „weiter“ als ein früherer.
 */
public enum BestState {
    /** Nichts, was für diesen Anlass zählt. */
    NONE,
    /** Mindestens eine Idee ohne „geplant für“ oder für diesen Anlass. */
    IDEA,
    /** Mindestens ein Geschenk in Arbeit für diesen Anlass. */
    IN_PROGRESS,
    /** Mindestens ein fertiges Geschenk für diesen Anlass. */
    READY,
    /** Für dieses Vorkommen des Anlasses wurde schon etwas verschenkt. */
    GIVEN
}
