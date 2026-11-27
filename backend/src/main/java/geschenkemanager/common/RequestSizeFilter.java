// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import geschenkemanager.image.ImageService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Weist zu große Anfragen ab, bevor ihr Inhalt gelesen wird: Ein Body über 64 KB ergibt 400
 * {@code MALFORMED_REQUEST}. Die größte erlaubte Eingabe der API ist sonst weit kleiner; alles darüber kann nur ein
 * Fehler oder ein Versuch sein, den Server mit Arbeit zu belasten.
 *
 * <p>Einzige Ausnahme ist das Hochladen eines Bildes ({@code PUT /gifts/{id}/image}): Dort sind 15 MB für die Datei
 * erlaubt, darüber 413 {@code FILE_TOO_LARGE}. Die Anfrage ist etwas größer als die Datei, weil das Formular
 * ({@code multipart/form-data}) einen Rahmen um sie legt (Trennzeilen, Dateiname, Inhaltstyp). Dieser Filter lässt
 * deshalb 15 MB plus 64 KB durch. Die genaue Grenze für die Datei selbst prüft danach der {@link ImageService}.
 *
 * <p>Die Größe steht im Header {@code Content-Length}. Eine Anfrage, die ihren Body stückweise ohne Längenangabe
 * schickt ({@code Transfer-Encoding}), wird ebenfalls abgewiesen, weil sich die Grenze sonst umgehen ließe; Browser
 * schicken die Länge immer mit.
 *
 * <p>Der Filter läuft als allererster, noch vor der Prüfung von CSRF-Token und Anmeldung: Diese Prüfung kann den
 * Body bereits lesen, und davor soll die Grenze schützen. Eine zu große Anfrage wird deshalb immer abgewiesen, auch
 * ohne Anmeldung oder Token.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestSizeFilter extends OncePerRequestFilter {

    /** Größte erlaubte Länge eines Bodys in Bytes; beim Hochladen eines Bildes der Zuschlag für den Rahmen. */
    static final long MAX_BODY_BYTES = 64 * 1024;

    /** Größte erlaubte Länge der Anfrage beim Hochladen eines Bildes. */
    static final long MAX_IMAGE_REQUEST_BYTES = ImageService.MAX_BYTES + MAX_BODY_BYTES;

    /**
     * Erkennt das Hochladen eines Bildes am dekodierten Pfad, wie Spring MVC ihn später zuordnet. Wer die Adresse
     * anders kodiert, um hier nicht erkannt zu werden, bekommt nur die kleinere Grenze.
     */
    private static final RequestMatcher IMAGE_UPLOAD = PathPatternRequestMatcher.withDefaults()
            .matcher(HttpMethod.PUT, WebConfiguration.API_PREFIX + "/gifts/*/image");

    private final ProblemWriter problems;

    RequestSizeFilter(ProblemWriter problems) {
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getHeader("Transfer-Encoding") != null) {
            problems.write(request, response, ProblemCode.MALFORMED_REQUEST);
            return;
        }
        boolean imageUpload = IMAGE_UPLOAD.matches(request);
        long limit = imageUpload ? MAX_IMAGE_REQUEST_BYTES : MAX_BODY_BYTES;
        if (request.getContentLengthLong() > limit) {
            problems.write(request, response, imageUpload ? ProblemCode.FILE_TOO_LARGE : ProblemCode.MALFORMED_REQUEST);
            return;
        }
        chain.doFilter(request, response);
    }
}
