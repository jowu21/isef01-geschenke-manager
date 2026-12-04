// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import geschenkemanager.image.ImageStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Das eigene Konto löschen (R.7). */
@Service
public class AccountService {

    private final AccountRepository accounts;
    private final ImageStore images;

    AccountService(AccountRepository accounts, ImageStore images) {
        this.accounts = accounts;
        this.images = images;
    }

    /**
     * Löscht das Konto mit allen Daten in einer Transaktion: ganz oder gar nicht (QZ-06, QZ-11). Danach kann sich
     * niemand mehr damit anmelden, und jede noch offene Sitzung endet bei ihrer nächsten Anfrage
     * ({@link ActiveAccountFilter}).
     *
     * <p>Die Bilder des Kontos sind Dateien und liegen nicht in der Datenbank. Sein ganzer Ordner im Bildverzeichnis
     * wird gelöscht, sobald die Transaktion abgeschlossen ist: die Bilder an Einträgen ebenso wie die Kopien in
     * Teilen-Links.
     *
     * <p>Ein Testkonto aus den Einstellungen legt der {@link AccountSeeder} beim nächsten Start der Anwendung leer
     * wieder an. Das ist hingenommen: Die Daten sind gelöscht, und die Testkonten sollen nach einem Neustart
     * wieder nutzbar sein.
     */
    @Transactional
    public void delete(UUID accountId) {
        accounts.delete(accountId);
        images.deleteAccountAfterCommit(accountId);
    }
}
