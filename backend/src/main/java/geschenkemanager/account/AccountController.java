// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Das eigene Konto ({@code /account} in {@code openapi.yaml}). */
@RestController
@RequestMapping("/account")
public class AccountController {

    private final AccountRepository accounts;
    private final AccountService accountService;

    AccountController(AccountRepository accounts, AccountService accountService) {
        this.accounts = accounts;
        this.accountService = accountService;
    }

    /** Das angemeldete Konto; die SPA erkennt daran, ob jemand angemeldet ist. */
    @GetMapping
    AccountResponse account(@AuthenticationPrincipal AccountPrincipal principal) {
        return accounts.findById(principal.accountId())
                .map(AccountResponse::of)
                // Das Konto wurde gelöscht, während die Sitzung noch bestand.
                .orElseThrow(() -> ApiException.of(ProblemCode.NOT_AUTHENTICATED));
    }

    /**
     * Löscht das Konto mit allen Daten und beendet diese Sitzung sofort. Die übrigen Sitzungen des Kontos enden bei
     * ihrer nächsten Anfrage ({@link ActiveAccountFilter}).
     */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal principal, HttpServletRequest request) {
        accountService.delete(principal.accountId());
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
