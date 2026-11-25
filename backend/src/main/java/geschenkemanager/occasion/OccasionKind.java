// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

/** Art eines Anlasses ({@code OccasionKind} in {@code openapi.yaml}): die festen Anlässe (E3.1) und eigene (E3.2). */
public enum OccasionKind {
    /** Geburtstag: Das Datum kommt je Person aus ihrem Geburtstag, der Anlass selbst hat keines. */
    BIRTHDAY("Geburtstag"),
    /** Weihnachten: jedes Jahr am 24.12. */
    CHRISTMAS("Weihnachten"),
    /** Eigener Anlass mit Name, Datum und Wiederholung. */
    CUSTOM(null);

    private final String fixedName;

    OccasionKind(String fixedName) {
        this.fixedName = fixedName;
    }

    /** Ob es ein fester Anlass ist, den jedes Konto genau einmal hat und der sich nicht ändern lässt. */
    public boolean isFixed() {
        return this != CUSTOM;
    }

    /** Name eines festen Anlasses für die Anzeige; {@code null} bei eigenen Anlässen. */
    String fixedName() {
        return fixedName;
    }
}
