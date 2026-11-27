// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.image.ImageStore;
import geschenkemanager.occasion.Occasion;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Was sich an Einträgen ändert, wenn sich ein Anlass oder eine Person ändert. Aufgerufen von den Services für Anlässe
 * und Personen, jeweils innerhalb ihrer Transaktion; so bleiben die Regeln über Einträge in diesem Paket.
 */
@Component
public class GiftReferences {

    private final GiftRepository gifts;
    private final ImageStore images;

    GiftReferences(GiftRepository gifts, ImageStore images) {
        this.gifts = gifts;
        this.images = images;
    }

    /**
     * Sperrt die Einträge, die auf den Anlass zeigen, bevor der Anlass selbst gesperrt wird; Änderungen an Einträgen
     * sperren in derselben Reihenfolge (erst Eintrag, dann Anlass). Ausnahme: Ein Eintrag, der genau dazwischen auf
     * den Anlass gelegt wurde, wird erst in {@link #releaseOccasion} gesperrt. Ändert ihn im selben Moment noch eine
     * dritte Anfrage, erkennt die Datenbank die gegenseitige Blockade und bricht eine der beiden ab.
     */
    public void lockGiftsOf(UUID accountId, UUID occasionId) {
        gifts.lockAllWithOccasion(accountId, occasionId);
    }

    /**
     * Ein eigener Anlass wird gleich gelöscht (Vertrag deleteOccasion): Geschenke dafür werden wieder Ideen (wie bei
     * {@code revert}), Ideen verlieren „geplant für“, vergangene Geschenke behalten seinen Namen.
     */
    public void releaseOccasion(UUID accountId, Occasion occasion) {
        for (UUID giftId : gifts.lockWithOccasion(accountId, occasion.id(), Phase.GIFT)) {
            gifts.revertToIdea(giftId);
        }
        gifts.releaseOccasionOfIdeas(accountId, occasion.id());
        gifts.releaseOccasionOfGiven(accountId, occasion.id(), occasion.name());
    }

    /** Ob die Person ein Geschenk (in Arbeit oder fertig) für ihren Geburtstag hat; dann bleibt der Geburtstag nötig. */
    public boolean birthdayInUse(UUID accountId, UUID personId) {
        return gifts.hasGiftForBirthday(accountId, personId);
    }

    /**
     * Die Person hat keinen Geburtstag mehr: Ihre Ideen für den Geburtstag verlieren „geplant für“ (Invariante I1).
     * Vergangene Geschenke behalten den Anlass, sie brauchen kein Geburtsdatum.
     */
    public void releaseBirthday(UUID accountId, UUID personId) {
        gifts.releaseBirthdayOfIdeas(accountId, personId);
    }

    /**
     * Die Person wird gleich gelöscht, ihre Einträge verschwinden über die Löschregel der Datenbank mit. Die Dateien
     * ihrer Bilder kennt die Datenbank danach nicht mehr, deshalb werden sie hier vorgemerkt: Sie werden gelöscht,
     * sobald die Transaktion abgeschlossen ist.
     */
    public void removeImagesOfPerson(UUID accountId, UUID personId) {
        images.deleteAfterCommit(accountId, gifts.imageIdsOfPerson(accountId, personId));
    }
}
