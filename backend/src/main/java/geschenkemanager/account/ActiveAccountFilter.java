// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Prüft bei jeder Anfrage mit Sitzung, ob es das angemeldete Konto noch gibt und ob es aktiv ist. Wenn nicht, wird
 * die Sitzung beendet, und die Anfrage läuft weiter, als wäre niemand angemeldet (also 401, wo eine Anmeldung nötig
 * ist).
 *
 * <p>So beendet {@code DELETE /account} alle Sitzungen des Kontos (R.7), auch die in anderen Browsern: Der Server
 * führt keine Liste der Sitzungen je Konto. Stattdessen fällt jede übrige Sitzung bei ihrer nächsten Anfrage hier
 * auf. Dasselbe gilt für ein Konto, das aus den Einstellungen entfernt und beim Start gesperrt wurde. Der Preis ist
 * eine kleine Abfrage der Tabelle {@code account} je angemeldeter Anfrage.
 *
 * <p>Der Filter gehört in die Kette von Spring Security ({@link SecurityConfiguration}), hinter die Prüfung des
 * CSRF-Tokens und vor die Prüfung der Anmeldung. Er ist deshalb keine Spring-Bean, sonst liefe er zusätzlich außerhalb
 * dieser Kette.
 */
class ActiveAccountFilter extends OncePerRequestFilter {

    private final AccountRepository accounts;

    ActiveAccountFilter(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AccountPrincipal principal
                && accounts.findById(principal.accountId()).isEmpty()) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
        }
        chain.doFilter(request, response);
    }
}
