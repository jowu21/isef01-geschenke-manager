// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

/**
 * Codes für Fehler in einzelnen Feldern ({@code errors[].code} im Schema {@code Problem} in {@code openapi.yaml}), je
 * mit einem neutralen Text für {@code message}.
 */
public enum FieldErrorCode {
    REQUIRED("Pflichtfeld."),
    TOO_LONG("Text zu lang."),
    OUT_OF_RANGE("Wert außerhalb des erlaubten Bereichs."),
    MALFORMED("Falscher Typ oder falsches Format."),
    INVALID_DATE("Dieses Datum gibt es nicht."),
    INVALID_URL("Keine gültige Adresse (http oder https)."),
    DATE_IN_FUTURE("Datum liegt in der Zukunft."),
    UNKNOWN_REFERENCE("Verweis auf einen unbekannten Eintrag."),
    DUPLICATE("Eintrag doppelt."),
    NOT_ALLOWED("Hier nicht erlaubt."),
    NOT_CHANGEABLE("Nicht änderbar."),
    BIRTHDAY_REQUIRED("Geburtstag fehlt.");

    private final String message;

    FieldErrorCode(String message) {
        this.message = message;
    }

    /** Neutraler Text für {@code message}. */
    public String message() {
        return message;
    }

    /**
     * Ordnet eine Regel der Bean Validation (Name der Annotation, z. B. {@code NotBlank}) einem Code zu. Regeln ohne
     * eigenen Code gelten als Formatfehler, ebenso ein Fehler ohne Angabe der Regel ({@code null}).
     *
     * <p>{@code Size} steht nur für eine Obergrenze ({@code max}); „darf nicht leer sein“ wird mit
     * {@code NotBlank} bzw. {@code NotEmpty} ausgedrückt.
     */
    public static FieldErrorCode forConstraint(String constraint) {
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> REQUIRED;
            case "Size" -> TOO_LONG;
            case null, default -> MALFORMED;
        };
    }
}
