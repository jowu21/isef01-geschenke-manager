// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Die vorbereiteten Konten aus den Einstellungen {@code geschenke.accounts[0].username}, {@code …password},
 * {@code …display-name}, {@code …test-account}. Es gibt keine Selbstregistrierung (R.4); am Server kommen die Werte aus
 * der Umgebung und stehen nie im Repository.
 *
 * @param accounts die Konten; fehlt die Einstellung, ist die Liste leer
 */
@ConfigurationProperties("geschenke")
public record AccountProperties(List<Entry> accounts) {

    /** Ersetzt eine fehlende Liste durch eine leere und kopiert sie, damit sie unveränderlich ist. */
    public AccountProperties {
        accounts = accounts == null ? List.of() : List.copyOf(accounts);
    }

    /**
     * Ein Konto aus den Einstellungen.
     *
     * @param username Benutzername
     * @param password Passwort im Klartext; gespeichert wird nur der Hash
     * @param displayName Anzeigename
     * @param testAccount ob es ein Testkonto ist
     */
    public record Entry(String username, String password, String displayName, boolean testAccount) {

        /** Ohne Passwort, damit es nicht versehentlich in einem Protokoll oder einer Fehlermeldung landet. */
        @Override
        public String toString() {
            return "Entry[username=" + username + ", displayName=" + displayName + ", testAccount=" + testAccount + "]";
        }
    }
}
