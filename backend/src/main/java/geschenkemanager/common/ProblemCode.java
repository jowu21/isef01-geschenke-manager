// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import java.util.Locale;

/**
 * Fehlercodes der API mit HTTP-Status und neutralem Titel: die Tabelle aus dem Schema {@code Problem} in
 * {@code openapi.yaml}. Das Frontend entscheidet anhand des Codes, was es anzeigt; die Texte sind nur Beiwerk.
 */
public enum ProblemCode {
    VALIDATION_FAILED(400, "Eingaben ungültig"),
    MALFORMED_REQUEST(400, "Anfrage nicht lesbar"),
    NOT_AUTHENTICATED(401, "Nicht angemeldet"),
    BAD_CREDENTIALS(401, "Benutzername oder Passwort falsch"),
    CSRF_INVALID(403, "CSRF-Token fehlt oder ist falsch"),
    NOT_A_TEST_ACCOUNT(403, "Nur für Testkonten"),
    NOT_FOUND(404, "Nicht gefunden"),
    METHOD_NOT_ALLOWED(405, "Methode für diese Adresse nicht vorgesehen"),
    INVALID_TRANSITION(409, "Statusübergang nicht erlaubt"),
    GIFT_GIVEN(409, "Vergangenes Geschenk, Aufgaben nicht änderbar"),
    TASK_NOT_CHECKABLE(409, "Aufgaben an Ideen nicht abhakbar"),
    FIXED_OCCASION(409, "Fester Anlass nicht änderbar oder löschbar"),
    NO_BIRTHDAY(409, "Person hat keinen Geburtstag"),
    OCCASION_IN_PAST(409, "Einmaliger Anlass ist vorbei"),
    BIRTHDAY_IN_USE(409, "Geburtstag wird von Geschenken verwendet"),
    NOTHING_TO_SHARE(409, "Keine Ideen bei den gewählten Personen"),
    FILE_TOO_LARGE(413, "Bild zu groß"),
    UNSUPPORTED_IMAGE(415, "Bildformat nicht unterstützt"),
    TOO_MANY_ATTEMPTS(429, "Zu viele Anmeldeversuche"),
    RATE_LIMITED(429, "Zu viele Abrufe"),
    INTERNAL_ERROR(500, "Unerwarteter Fehler im Server");

    private final int status;
    private final String title;

    ProblemCode(int status, String title) {
        this.status = status;
        this.title = title;
    }

    /** HTTP-Status, mit dem dieser Fehler gemeldet wird. */
    public int status() {
        return status;
    }

    /** Kurzer, neutraler Text für {@code title}. */
    public String title() {
        return title;
    }

    /** Adresse für {@code type}, z. B. {@code /api/problems/not-found}. */
    public String type() {
        return "/api/problems/" + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * Code für Fehler, die Spring oder der Server selbst melden und für die es nur einen HTTP-Status gibt.
     *
     * <p>Ein falscher {@code Content-Type} (415) oder ein nicht erfüllbarer {@code Accept}-Header (406) gilt als
     * „Anfrage nicht lesbar“: Der Vertrag kennt 415 nur für Bilder und 406 gar nicht. 413 meldet Spring nur, wenn
     * eine hochgeladene Datei seine eigene Grenze übersteigt (siehe {@code application.properties}); das ist ein zu
     * großes Bild. Für jeden anderen Status ohne
     * eigene Zeile gibt es keinen passenden Code; er wird als unerwarteter Fehler gemeldet, damit die Lücke auffällt
     * und nicht still zu einer falschen Auskunft an das Frontend wird.
     */
    public static ProblemCode forStatus(int status) {
        return switch (status) {
            case 400, 406, 415 -> MALFORMED_REQUEST;
            case 401 -> NOT_AUTHENTICATED;
            case 404 -> NOT_FOUND;
            case 405 -> METHOD_NOT_ALLOWED;
            case 413 -> FILE_TOO_LARGE;
            default -> INTERNAL_ERROR;
        };
    }
}
