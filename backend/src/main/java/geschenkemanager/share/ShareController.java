// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import geschenkemanager.account.AccountPrincipal;
import geschenkemanager.gift.GiftImageController;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Teilen-Links ({@code /shares} und {@code /public/shares} in {@code openapi.yaml}).
 *
 * <p>Anlegen geht nur angemeldet. Die Ansicht und ihre Bilder unter {@code /public} sind die einzigen fachlichen
 * Adressen ohne Anmeldung (Freigabe in {@code SecurityConfiguration}). Die Header und die Begrenzung der Abrufe für alles unter
 * {@code /public} setzt der {@link PublicShareFilter}, auch bei Fehlern. Deshalb steht davon hier nichts.
 */
@RestController
public class ShareController {

    private final ShareService shares;

    ShareController(ShareService shares) {
        this.shares = shares;
    }

    @PostMapping("/shares")
    @ResponseStatus(HttpStatus.CREATED)
    Share create(@AuthenticationPrincipal AccountPrincipal principal, @RequestBody JsonNode body) {
        return shares.create(principal.accountId(), body);
    }

    /** Öffentliche Ansicht. Das Token kommt als Text an, seine Form prüft der {@link ShareService}. */
    @GetMapping("/public/shares/{token}")
    PublicShare publicShare(@PathVariable String token) {
        return shares.find(token);
    }

    /**
     * Bild einer geteilten Idee als {@code image/webp}, ohne Anmeldung. {@code imageId} ist die Kennung der Bildkopie
     * aus der Ansicht, nicht die eines Eintrags; ob sie zum Token gehört, prüft der {@link ShareService}. Header und
     * Begrenzung der Abrufe wie bei der Ansicht: derselbe Filter, derselbe Zähler.
     */
    @GetMapping("/public/shares/{token}/images/{imageId}")
    ResponseEntity<Resource> publicImage(@PathVariable String token, @PathVariable UUID imageId) {
        return ResponseEntity.ok()
                .contentType(GiftImageController.WEBP)
                .body(new FileSystemResource(shares.imageFile(token, imageId)));
    }
}
