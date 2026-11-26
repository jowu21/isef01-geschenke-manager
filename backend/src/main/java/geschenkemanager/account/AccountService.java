// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Das eigene Konto löschen (R.7). */
@Service
public class AccountService {

    private final AccountRepository accounts;

    AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /**
     * Löscht das Konto mit allen Daten in einer Transaktion: ganz oder gar nicht (QZ-06, QZ-11). Danach kann sich
     * niemand mehr damit anmelden, und jede noch offene Sitzung endet bei ihrer nächsten Anfrage
     * ({@link ActiveAccountFilter}).
     *
     * <p>Ein Testkonto aus den Einstellungen legt der {@link AccountSeeder} beim nächsten Start der Anwendung leer
     * wieder an. Das ist hingenommen: Die Daten sind gelöscht, und die Testkonten sollen nach einem Neustart
     * wieder nutzbar sein.
     */
    @Transactional
    public void delete(UUID accountId) {
        accounts.delete(accountId);
    }
}
