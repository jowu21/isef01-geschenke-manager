// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Das eigene Konto ({@code /account} in {@code openapi.yaml}). */
@RestController
@RequestMapping("/account")
public class AccountController {

    private final AccountRepository accounts;

    AccountController(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Das angemeldete Konto; die SPA erkennt daran, ob jemand angemeldet ist. */
    @GetMapping
    AccountResponse account(@AuthenticationPrincipal AccountPrincipal principal) {
        return accounts.findById(principal.accountId())
                .map(AccountResponse::of)
                // Das Konto wurde gelöscht, während die Sitzung noch bestand.
                .orElseThrow(() -> ApiException.of(ProblemCode.NOT_AUTHENTICATED));
    }
}
