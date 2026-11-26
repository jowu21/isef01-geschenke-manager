// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import geschenkemanager.common.ProblemCode;
import geschenkemanager.common.ProblemWriter;
import geschenkemanager.common.WebConfiguration;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.OptionalLong;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gilt für jede Anfrage unter {@code /api/v1/public}, also für alles, was ohne Anmeldung über einen Teilen-Link
 * erreichbar ist (Vertrag getPublicShare, QZ-10).
 *
 * <ul>
 *   <li>Setzt drei Header: {@code Cache-Control: no-store} (weder Browser noch Proxy speichern die Antwort),
 *       {@code Referrer-Policy: no-referrer} (vom Vertrag verlangt. Wirkt, wenn die Adresse direkt aufgerufen wird,
 *       nicht für Links in der Seite {@code /geteilt/…}, die ihren Header selbst braucht) und {@code X-Robots-Tag: noindex} (Suchmaschinen nehmen die Seite nicht auf).
 *   <li>Begrenzt die Abrufe je Adresse ({@link PublicRateLimit}). Darüber 429 {@code RATE_LIMITED} mit
 *       {@code Retry-After}.
 * </ul>
 *
 * <p>Das steht in einem Filter und nicht im Controller, weil es auch für Antworten gilt, die kein Controller erzeugt:
 * 404 bei einer unbekannten Adresse unter {@code /public} und 429. Der Filter läuft vor Spring Security, direkt nach
 * der Prüfung der Größe der Anfrage. Ein abgewiesener Abruf kostet so fast keine Arbeit.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class PublicShareFilter extends OncePerRequestFilter {

    /**
     * Erkennt Anfragen unter {@code /api/v1/public} auf dieselbe Weise wie die Freigabe in Spring Security: am
     * dekodierten Pfad. Ein Vergleich mit der rohen Adresse ließe sich umgehen, denn {@code /api/v1/publi%63/...}
     * führt zum selben Endpunkt, beginnt als Text aber nicht mit {@code /api/v1/public}.
     */
    private static final RequestMatcher PUBLIC =
            PathPatternRequestMatcher.withDefaults().matcher(WebConfiguration.PUBLIC_PATHS);

    private final PublicRateLimit rateLimit;
    private final ProblemWriter problems;

    PublicShareFilter(PublicRateLimit rateLimit, ProblemWriter problems) {
        this.rateLimit = rateLimit;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !PUBLIC.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("X-Robots-Tag", "noindex");

        // Adresse des Clients: hinter dem Proxy die aus X-Forwarded-For (server.forward-headers-strategy).
        OptionalLong secondsToWait = rateLimit.secondsToWait(request.getRemoteAddr());
        if (secondsToWait.isPresent()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(secondsToWait.getAsLong()));
            problems.write(request, response, ProblemCode.RATE_LIMITED);
            return;
        }
        chain.doFilter(request, response);
    }
}
