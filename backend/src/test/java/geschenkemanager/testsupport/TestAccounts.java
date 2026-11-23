// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

/**
 * Erfundene Konten nur für Tests; dieselben Werte stehen in {@code application-test.properties} unter
 * {@code geschenke.accounts[…]}. Die Zugangsdaten der echten Testkonten (R.4) stehen nie im Repository.
 *
 * <p>{@link #CARLA} und {@link #DORA} nutzen nur die Tests der Fehlversuchssperre, damit eine Sperre keine anderen
 * Tests stört. {@link #EMIL} ist kein Testkonto ({@code testAccount = false}).
 */
public final class TestAccounts {

    private TestAccounts() {}

    /** Ein Konto: Benutzername, Passwort, Anzeigename, Testkonto ja/nein. */
    public record Account(String username, String password, String displayName, boolean testAccount) {}

    public static final Account ANNA = new Account("anna", "anna-passwort-nur-fuer-tests", "Anna Test", true);

    public static final Account BERT = new Account("bert", "bert-passwort-nur-fuer-tests", "Bert Test", true);

    public static final Account CARLA = new Account("carla", "carla-passwort-nur-fuer-tests", "Carla Sperrtest", true);

    public static final Account DORA = new Account("dora", "dora-passwort-nur-fuer-tests", "Dora Sperrtest", true);

    public static final Account EMIL =
            new Account("emil", "emil-passwort-nur-fuer-tests", "Emil Kein Testkonto", false);
}
