// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Weist zu große Anfragen ab, bevor ihr Inhalt gelesen wird: Ein Body über 64 KB ergibt 400
 * {@code MALFORMED_REQUEST}. Die größte erlaubte Eingabe der API ist weit kleiner; alles darüber kann nur ein Fehler
 * oder ein Versuch sein, den Server mit Arbeit zu belasten.
 *
 * <p>Die Größe steht im Header {@code Content-Length}. Eine Anfrage, die ihren Body stückweise ohne Längenangabe
 * schickt ({@code Transfer-Encoding}), wird ebenfalls abgewiesen, weil sich die Grenze sonst umgehen ließe; Browser
 * schicken die Länge immer mit.
 *
 * <p>Der Filter läuft als allererster, noch vor der Prüfung von CSRF-Token und Anmeldung: Diese Prüfung kann den
 * Body bereits lesen, und davor soll die Grenze schützen. Eine zu große Anfrage ergibt deshalb immer 400, auch ohne
 * Anmeldung oder Token.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestSizeFilter extends OncePerRequestFilter {

    /** Größte erlaubte Länge eines Bodys in Bytes. */
    static final long MAX_BODY_BYTES = 64 * 1024;

    private final ProblemWriter problems;

    RequestSizeFilter(ProblemWriter problems) {
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean withoutLength = request.getHeader("Transfer-Encoding") != null;
        if (request.getContentLengthLong() > MAX_BODY_BYTES || withoutLength) {
            problems.write(request, response, ProblemCode.MALFORMED_REQUEST);
            return;
        }
        chain.doFilter(request, response);
    }
}
