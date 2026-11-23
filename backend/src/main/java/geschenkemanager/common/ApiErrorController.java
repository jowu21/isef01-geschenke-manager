// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fehlerseite für Fehler, die nicht in einem Controller entstehen, sondern davor, z. B. in einem Filter. Der Server
 * leitet solche Fälle intern an {@code /error} weiter; ohne diese Klasse käme dort die Standardantwort von Spring Boot
 * statt des Fehlerformats der API ({@link Problem}).
 *
 * <p>Nicht erfasst sind Anfragen, die der Server schon beim Lesen abweist (z. B. eine fehlerhaft kodierte Adresse):
 * Sie erreichen die Anwendung nie und bekommen die knappe Fehlerseite des Servers ohne technische Einzelheiten.
 */
@RestController
public class ApiErrorController implements ErrorController {

    /** Adresse, an die der Server Fehler intern weiterleitet (Standard von Spring Boot). */
    static final String PATH = "/error";

    @RequestMapping(PATH)
    ResponseEntity<Object> error(HttpServletRequest request) {
        // Beides setzt der Server bei der Weiterleitung; bei einem direkten Aufruf von /error fehlt es.
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        Object originalPath = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);

        ProblemCode code = status instanceof Integer value ? ProblemCode.forStatus(value) : ProblemCode.NOT_FOUND;
        String path = originalPath instanceof String value ? value : request.getRequestURI();
        return Problem.of(code, path).toResponse();
    }
}
