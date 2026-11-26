// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import geschenkemanager.account.AccountPrincipal;
import org.springframework.http.HttpStatus;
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
 * <p>Anlegen geht nur angemeldet. Die Ansicht unter {@code /public} ist die einzige fachliche Adresse ohne Anmeldung
 * (Freigabe in {@code SecurityConfiguration}). Die Header und die Begrenzung der Abrufe für alles unter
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
}
