// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.FieldErrorCode;
import geschenkemanager.common.ProblemCode;
import geschenkemanager.image.ImageService;
import geschenkemanager.image.ImageStore;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Das Bild eines Eintrags hochladen, ausliefern und entfernen (E8.2, ENT-06). Ein Eintrag hat höchstens ein Bild; ein
 * neues ersetzt das alte.
 *
 * <p>Diese Klasse hat absichtlich keine eigene Transaktion: Die Umwandlung eines Bildes kann Sekunden dauern, und so
 * lange soll weder eine Verbindung zur Datenbank belegt noch der Eintrag gesperrt sein. Gespeichert wird danach in
 * einer kurzen Transaktion ({@link GiftService#replaceImage}).
 */
@Service
public class GiftImageService {

    private final GiftService gifts;
    private final ImageService images;
    private final ImageStore store;

    GiftImageService(GiftService gifts, ImageService images, ImageStore store) {
        this.gifts = gifts;
        this.images = images;
        this.store = store;
    }

    /**
     * Lädt ein Bild hoch oder ersetzt das bisherige. Reihenfolge der Prüfung: 404 (Eintrag) → 400 (Teil {@code file}
     * fehlt) → 413/415 (Datei). Ein fremder oder unbekannter Eintrag ist also 404, bevor irgendetwas umgewandelt wird.
     *
     * <p>Die neue Datei liegt schon in der Ablage, wenn der Eintrag gespeichert wird. Scheitert das Speichern (etwa
     * weil der Eintrag inzwischen gelöscht wurde), wird sie wieder entfernt.
     */
    public Gift put(UUID accountId, UUID giftId, MultipartFile file) {
        gifts.get(accountId, giftId);
        if (file == null) {
            throw ApiException.validation("file", FieldErrorCode.REQUIRED);
        }
        UUID imageId = images.store(accountId, file);
        try {
            return gifts.replaceImage(accountId, giftId, imageId);
        } catch (RuntimeException e) {
            store.delete(accountId, imageId);
            throw e;
        }
    }

    /** Die Bilddatei des Eintrags; 404, wenn es den Eintrag in diesem Konto nicht gibt oder er kein Bild hat. */
    public Path file(UUID accountId, UUID giftId) {
        return gifts.imageId(accountId, giftId)
                .flatMap(imageId -> store.find(accountId, imageId))
                .orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
    }

    /** Entfernt das Bild. Hat der Eintrag keines, bleibt er unverändert (kein Fehler). */
    public Gift delete(UUID accountId, UUID giftId) {
        return gifts.replaceImage(accountId, giftId, null);
    }
}
