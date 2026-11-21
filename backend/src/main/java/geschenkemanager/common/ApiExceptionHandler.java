// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import geschenkemanager.common.Problem.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Übersetzt Fehler aus allen Controllern in das Fehlerformat der API ({@link Problem}).
 *
 * <p>Die Oberklasse von Spring kennt bereits alle üblichen Fehler einer Anfrage (unbekannte Adresse, falsche Methode,
 * nicht lesbarer Body, ungültige Eingabe …) samt HTTP-Status und reicht sie an
 * {@link #handleExceptionInternal(Exception, Object, HttpHeaders, HttpStatusCode, WebRequest)} weiter. Dort entsteht
 * die Antwort im Fehlerformat; der Status richtet sich dabei nach dem Code aus dem Vertrag und kann deshalb von dem
 * abweichen, den Spring vorschlägt (z. B. 404 statt 400 bei einer ungültigen ID im Pfad). Alles, was sonst niemand
 * behandelt, landet in {@link #unexpected(Exception, HttpServletRequest)}.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ServletWebRequest servletRequest = (ServletWebRequest) request;
        HttpServletResponse response = servletRequest.getResponse();
        if (response != null && response.isCommitted()) {
            // Die Antwort ist schon unterwegs; ein Fehlertext käme zu spät.
            LOG.warn(
                    "Fehler nach Beginn der Antwort bei {}",
                    servletRequest.getRequest().getRequestURI(),
                    ex);
            return null;
        }
        String path = servletRequest.getRequest().getRequestURI();
        Problem problem = switch (ex) {
            case MethodArgumentNotValidException invalid -> Problem.validation(path, fieldErrors(invalid));
            case HttpMessageNotReadableException unreadable -> unreadableBody(unreadable, path);
            case MethodArgumentTypeMismatchException mismatch -> wrongParameter(mismatch, path);
            default -> Problem.of(ProblemCode.forStatus(statusCode.value()), path);
        };
        if (problem.status() >= 500) {
            LOG.error("Fehler bei {}", path, ex);
        }
        // Header von Spring bleiben erhalten (z. B. Allow bei 405), nur der Inhaltstyp wird ersetzt.
        HttpHeaders responseHeaders = new HttpHeaders(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return ResponseEntity.status(problem.status()).headers(responseHeaders).body(problem);
    }

    /** Fehler, den die Anwendung selbst festgestellt hat: Code und Angaben stehen schon fest. */
    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> known(ApiException ex, HttpServletRequest request) {
        String path = request.getRequestURI();
        Problem problem = ex.errors() == null ? Problem.of(ex.code(), path) : Problem.validation(path, ex.errors());
        ResponseEntity.BodyBuilder response =
                ResponseEntity.status(problem.status()).contentType(MediaType.APPLICATION_PROBLEM_JSON);
        if (ex.retryAfterSeconds() != null) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfterSeconds()));
        }
        return response.body(problem);
    }

    /** Unerwarteter Fehler: Einzelheiten nur ins Protokoll, nie in die Antwort (QZ-09). */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception ex, HttpServletRequest request) {
        LOG.error("Unerwarteter Fehler bei {}", request.getRequestURI(), ex);
        return Problem.of(ProblemCode.INTERNAL_ERROR, request.getRequestURI()).toResponse();
    }

    /** Verstöße gegen die Regeln an den Feldern (Bean Validation) als Liste je Feld. */
    private static List<FieldError> fieldErrors(MethodArgumentNotValidException ex) {
        return ex.getBindingResult().getFieldErrors().stream()
                .map(error -> FieldError.of(error.getField(), FieldErrorCode.forConstraint(error.getCode())))
                .toList();
    }

    /**
     * Der Body ließ sich nicht in die erwartete Eingabe umwandeln. Kann die JSON-Bibliothek Jackson das Feld nennen
     * (falscher Typ, falsches Format), ist es ein Feldfehler {@code MALFORMED}. Sonst ist die Anfrage als Ganzes
     * nicht lesbar: kein gültiges JSON, kein Body oder kein Objekt an der Wurzel.
     */
    private static Problem unreadableBody(HttpMessageNotReadableException ex, String path) {
        if (ex.getCause() instanceof MismatchedInputException mismatch
                && !mismatch.getPath().isEmpty()) {
            FieldError error = FieldError.of(fieldPath(mismatch.getPath()), FieldErrorCode.MALFORMED);
            return Problem.validation(path, List.of(error));
        }
        return Problem.of(ProblemCode.MALFORMED_REQUEST, path);
    }

    /**
     * Ein Wert aus der Adresse passt nicht zum erwarteten Typ. Eine ungültige ID im Pfad (keine UUID) kann es nicht
     * geben, also 404 wie bei jeder unbekannten ID; ein falscher Abfrageparameter ist ein Feldfehler.
     */
    private static Problem wrongParameter(MethodArgumentTypeMismatchException ex, String path) {
        if (ex.getParameter().hasParameterAnnotation(PathVariable.class)) {
            return Problem.of(ProblemCode.NOT_FOUND, path);
        }
        return Problem.validation(path, List.of(FieldError.of(ex.getName(), FieldErrorCode.MALFORMED)));
    }

    /** Baut aus dem Weg durch das JSON den Feldnamen, z. B. {@code inner.value} oder {@code refs[1]}. */
    private static String fieldPath(List<JacksonException.Reference> references) {
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference reference : references) {
            if (reference.getPropertyName() != null) {
                if (!path.isEmpty()) {
                    path.append('.');
                }
                path.append(reference.getPropertyName());
            } else {
                path.append('[').append(reference.getIndex()).append(']');
            }
        }
        return path.toString();
    }
}
