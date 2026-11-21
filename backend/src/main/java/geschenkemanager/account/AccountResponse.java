// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

/**
 * Das Konto, wie die API es zeigt (Schema {@code Account} in {@code openapi.yaml}); ohne Kennung und ohne Passwort-Hash.
 *
 * @param username Benutzername
 * @param displayName Anzeigename
 * @param testAccount ob es ein Testkonto ist
 */
public record AccountResponse(String username, String displayName, boolean testAccount) {

    static AccountResponse of(Account account) {
        return new AccountResponse(account.username(), account.displayName(), account.testAccount());
    }
}
