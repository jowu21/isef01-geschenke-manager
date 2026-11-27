// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.account.AccountPrincipal;
import java.time.Duration;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Das Bild eines Eintrags ({@code /gifts/{giftId}/image} in {@code openapi.yaml}). Hochladen und Entfernen antworten
 * wie jede Aktion an einem Eintrag mit dem ganzen Eintrag.
 */
@RestController
@RequestMapping("/gifts/{giftId}/image")
public class GiftImageController {

    /** Inhaltstyp jedes ausgelieferten Bildes: Gespeichert wird immer WebP. */
    public static final MediaType WEBP = MediaType.parseMediaType("image/webp");

    private final GiftImageService images;

    GiftImageController(GiftImageService images) {
        this.images = images;
    }

    /**
     * Die Datei kommt als Formular ({@code multipart/form-data}) im Teil {@code file}. Fehlt der Teil, ist
     * {@code file} hier {@code null}; den Fehler dazu meldet der Service, nachdem er den Eintrag geprüft hat.
     */
    @PutMapping
    Gift put(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID giftId,
            @RequestParam(name = "file", required = false) MultipartFile file) {
        return images.put(principal.accountId(), giftId, file);
    }

    /**
     * Liefert das Bild als {@code image/webp}. Der Browser darf es eine Stunde lang behalten, aber kein Proxy
     * dazwischen ({@code private}): Unter dieser Adresse ändert sich das Bild nie, denn {@code imageUrl} nennt mit
     * {@code ?v=} die Kennung des Bildes, und ein neues Bild hat eine neue Kennung.
     */
    @GetMapping
    ResponseEntity<Resource> get(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID giftId) {
        return ResponseEntity.ok()
                .contentType(WEBP)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(new FileSystemResource(images.file(principal.accountId(), giftId)));
    }

    @DeleteMapping
    Gift delete(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID giftId) {
        return images.delete(principal.accountId(), giftId);
    }
}
