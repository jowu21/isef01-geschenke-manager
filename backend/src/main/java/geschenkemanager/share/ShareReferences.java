// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Was sich an Teilen-Links ändert, wenn eine Person oder ein Eintrag gelöscht wird (ENT-10). Aufgerufen von den
 * Services für Personen und Einträge, jeweils innerhalb ihrer Transaktion und nachdem sie die Person bzw. den Eintrag
 * gesperrt haben. So bleiben die Regeln über Teilen-Links in diesem Paket.
 */
@Component
public class ShareReferences {

    private final ShareRepository shares;

    ShareReferences(ShareRepository shares) {
        this.shares = shares;
    }

    /** Die Person wird gleich gelöscht: Jeder Link, in dem sie vorkommt, wird ganz gelöscht (Vertrag deletePerson). */
    public void removePerson(UUID accountId, UUID personId) {
        shares.deleteSharesWithPerson(accountId, personId);
    }

    /**
     * Der Eintrag wird gleich gelöscht: Er verschwindet aus allen Links, egal welchen Status er inzwischen hat. Ein
     * Link, der dadurch leer wird, wird gelöscht (Vertrag deleteGift).
     */
    public void removeGift(UUID accountId, UUID giftId) {
        shares.removeGift(accountId, giftId);
    }
}
