// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

/**
 * Phase eines Eintrags, wie sie in der Spalte {@code gift.phase} steht. Die API zeigt stattdessen den
 * {@link GiftStatus}: Für ein Geschenk ({@link #GIFT}) folgt aus den Aufgaben, ob es in Arbeit oder fertig ist.
 */
enum Phase {
    /** Idee, optional „geplant für“ einen Anlass. */
    IDEA,
    /** Geschenk für einen bestimmten Anlass, in Arbeit oder fertig. */
    GIFT,
    /** Vergangenes Geschenk mit Datum. */
    GIVEN
}
