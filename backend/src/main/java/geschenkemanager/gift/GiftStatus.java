// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

/** Status eines Eintrags, wie die API ihn zeigt ({@code GiftStatus} in {@code openapi.yaml}, ENT-01). */
public enum GiftStatus {
    /** Geschenkidee. */
    IDEA,
    /** Geschenk in Arbeit: keine Aufgabe oder mindestens eine offen. */
    IN_PROGRESS,
    /** Geschenk fertig: mindestens eine Aufgabe, alle erledigt. */
    READY,
    /** Vergangenes Geschenk. */
    GIVEN
}
