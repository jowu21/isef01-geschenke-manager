// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Schreibt eine Fehlerantwort ({@link Problem}) direkt in die Antwort. Gebraucht wird das dort, wo ein Fehler schon vor
 * den Controllern entsteht und der {@link ApiExceptionHandler} deshalb nicht greift: bei der Prüfung von Anmeldung und
 * CSRF-Token und bei zu großen Anfragen ({@link RequestSizeFilter}).
 */
@Component
public class ProblemWriter {

    private final JsonMapper json;

    ProblemWriter(JsonMapper json) {
        this.json = json;
    }

    /** Antwortet mit dem Status des Codes und dem Fehler als {@code application/problem+json}. */
    public void write(HttpServletRequest request, HttpServletResponse response, ProblemCode code) throws IOException {
        Problem problem = Problem.of(code, request.getRequestURI());
        response.setStatus(problem.status());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(json.writeValueAsBytes(problem));
    }
}
