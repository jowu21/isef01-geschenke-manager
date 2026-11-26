// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

/** Art einer Benachrichtigung ({@code NotificationType} in {@code openapi.yaml}). */
public enum NotificationType {
    /** Geburtstag einer Person in höchstens 30 Tagen (E6.2). */
    BIRTHDAY,
    /** Wöchentliche Erinnerung an Weihnachten im Dezember (E7.1). */
    CHRISTMAS_WEEKLY
}
