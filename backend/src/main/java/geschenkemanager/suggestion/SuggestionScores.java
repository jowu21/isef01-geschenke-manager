// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import geschenkemanager.gift.GiftStatus;

/**
 * Punktetabelle der Vorschläge (E12.5). <b>Das ist die eine Stelle zum Anpassen:</b> Wer die Gewichtung ändern will,
 * ändert hier die Zahlen und sonst nichts.
 *
 * <p>So wird gerechnet ({@link SuggestionService}): Jedes Thema des Katalogs (Kochen, Lesen …) sammelt Punkte. Jeder
 * Eintrag der Person, der das Thema trifft (Stichwort in Titel oder Beschreibung oder der Tag des Themas am Eintrag),
 * bringt einmal die Punkte seiner Zeile. Trägt die Person selbst den Tag des Themas als Interesse, kommt
 * {@link #INTEREST_TAG} dazu. Ein Thema ohne Punkte liefert keine Vorschläge. Die Themen mit den meisten Punkten stehen
 * vorne.
 *
 * <p>Je Fall steht hier ein fertiger Wert. Es gibt keine Rechnung „Gewicht mal Faktor“, damit sich jeder Fall für sich
 * lesen und ändern lässt.
 *
 * <table>
 *   <caption>Punkte je Fall</caption>
 *   <tr><th>Fall</th><th>Punkte</th></tr>
 *   <tr><td>vergangenes Geschenk, Reaktion 4 oder 5</td><td>4,5</td></tr>
 *   <tr><td>vergangenes Geschenk, Reaktion 3 oder keine</td><td>3</td></tr>
 *   <tr><td>Geschenkidee (auch ein Geschenk in Arbeit oder fertig)</td><td>3</td></tr>
 *   <tr><td>vergangenes Geschenk, Reaktion 2</td><td>1,5</td></tr>
 *   <tr><td>Interessen-Tag der Person</td><td>1</td></tr>
 *   <tr><td>vergangenes Geschenk, Reaktion 1</td><td>0</td></tr>
 * </table>
 *
 * <p>Was dabei gelten soll (E12.5): Einträge zählen mehr als ein Interessen-Tag der Person. Eine gute Reaktion verstärkt,
 * Reaktion 2 schwächt ab, und ein Geschenk mit Reaktion 1 (hat nicht gefallen) liefert keinen Beitrag. Die Tests
 * prüfen nur diese Reihenfolgen, nicht die Zahlen.
 */
public final class SuggestionScores {

    /** Vergangenes Geschenk mit Reaktion 4 oder 5: hat gefallen, verstärkt. */
    static final double GIVEN_REACTION_4_OR_5 = 4.5;

    /** Vergangenes Geschenk mit Reaktion 3 oder ohne Reaktion: neutral. */
    static final double GIVEN_REACTION_3_OR_NONE = 3;

    /** Geschenkidee. Ein Geschenk in Arbeit oder fertig zählt gleich, es war vorher eine Idee. */
    static final double IDEA = 3;

    /** Vergangenes Geschenk mit Reaktion 2: abgeschwächt. */
    static final double GIVEN_REACTION_2 = 1.5;

    /** Interessen-Tag der Person selbst, schwächer als jeder Eintrag mit Beitrag. */
    static final double INTEREST_TAG = 1;

    /** Vergangenes Geschenk mit Reaktion 1: hat nicht gefallen, kein Beitrag. */
    static final double GIVEN_REACTION_1 = 0;

    private SuggestionScores() {}

    /**
     * Punkte eines Eintrags, der ein Thema trifft: sucht die passende Zeile der Tabelle.
     *
     * @param status Status des Eintrags
     * @param reaction Reaktion 1 bis 5 oder {@code null}; nur vergangene Geschenke haben eine
     */
    static double ofEntry(GiftStatus status, Integer reaction) {
        if (status != GiftStatus.GIVEN) {
            return IDEA;
        }
        if (reaction == null) {
            return GIVEN_REACTION_3_OR_NONE;
        }
        return switch (reaction) {
            case 4, 5 -> GIVEN_REACTION_4_OR_5;
            case 3 -> GIVEN_REACTION_3_OR_NONE;
            case 2 -> GIVEN_REACTION_2;
            default -> GIVEN_REACTION_1;
        };
    }
}
