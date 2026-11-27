// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import geschenkemanager.image.ImageStore;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Was sich an Teilen-Links ändert, wenn eine Person oder ein Eintrag gelöscht wird (ENT-10). Aufgerufen von den
 * Services für Personen und Einträge, jeweils innerhalb ihrer Transaktion und nachdem sie die Person bzw. den Eintrag
 * gesperrt haben. So bleiben die Regeln über Teilen-Links in diesem Paket.
 *
 * <p>Die Bildkopien eines Links sind Dateien. Verschwindet eine kopierte Idee aus der Datenbank, wird ihre Datei
 * vorgemerkt und gelöscht, sobald die Transaktion abgeschlossen ist.
 */
@Component
public class ShareReferences {

    private final ShareRepository shares;
    private final ImageStore images;

    ShareReferences(ShareRepository shares, ImageStore images) {
        this.shares = shares;
        this.images = images;
    }

    /** Die Person wird gleich gelöscht: Jeder Link, in dem sie vorkommt, wird ganz gelöscht (Vertrag deletePerson). */
    public void removePerson(UUID accountId, UUID personId) {
        images.deleteAfterCommit(accountId, shares.imageIdsOfSharesWithPerson(accountId, personId));
        shares.deleteSharesWithPerson(accountId, personId);
    }

    /**
     * Der Eintrag wird gleich gelöscht: Er verschwindet aus allen Links, egal welchen Status er inzwischen hat. Ein
     * Link, der dadurch leer wird, wird gelöscht (Vertrag deleteGift).
     */
    public void removeGift(UUID accountId, UUID giftId) {
        images.deleteAfterCommit(accountId, shares.imageIdsOfGift(accountId, giftId));
        shares.removeGift(accountId, giftId);
    }
}
