// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import geschenkemanager.common.Problem.FieldError;
import java.util.List;

/**
 * Ein Fehler, den die Anwendung selbst feststellt und der als Fehlerantwort der API ({@link Problem}) zum Aufrufer
 * gehen soll, z. B. „nicht gefunden“ oder „Eingaben ungültig“. Der {@link ApiExceptionHandler} macht daraus die Antwort.
 */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ProblemCode code;
    private final transient List<FieldError> errors;
    private final Long retryAfterSeconds;

    private ApiException(ProblemCode code, List<FieldError> errors, Long retryAfterSeconds) {
        super(code.name());
        this.code = code;
        this.errors = errors == null ? null : List.copyOf(errors);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /** Fehler mit einem Code aus dem Vertrag, ohne weitere Angaben. */
    public static ApiException of(ProblemCode code) {
        return new ApiException(code, null, null);
    }

    /** Eingabefehler ({@code VALIDATION_FAILED}) mit den Fehlern je Feld. */
    public static ApiException validation(List<FieldError> errors) {
        return new ApiException(ProblemCode.VALIDATION_FAILED, errors, null);
    }

    /** Eingabefehler ({@code VALIDATION_FAILED}) in genau einem Feld. */
    public static ApiException validation(String field, FieldErrorCode fieldCode) {
        return validation(List.of(FieldError.of(field, fieldCode)));
    }

    /** Fehler, bei dem der Aufrufer erst nach einer Wartezeit wiederkommen soll (Header {@code Retry-After}). */
    public static ApiException retryAfter(ProblemCode code, long seconds) {
        return new ApiException(code, null, seconds);
    }

    /** Code aus dem Vertrag. */
    public ProblemCode code() {
        return code;
    }

    /** Fehler je Feld; {@code null} außer bei Eingabefehlern. */
    public List<FieldError> errors() {
        return errors;
    }

    /** Wartezeit in Sekunden für den Header {@code Retry-After}; {@code null}, wenn es keine gibt. */
    public Long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
