// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Fehlerantwort der API nach RFC 9457 (Schema {@code Problem} in {@code openapi.yaml}).
 *
 * <p>Enthält nur neutrale Texte, nie Meldungen aus Ausnahmen oder Klassennamen. {@code errors} gibt es nur bei
 * Eingabefehlern ({@code VALIDATION_FAILED}); sonst fehlt das Feld.
 *
 * @param type Adresse der Fehlerart
 * @param title kurzer Text zur Fehlerart
 * @param status HTTP-Status
 * @param detail nähere Erläuterung, derzeit immer leer
 * @param instance Pfad der Anfrage
 * @param code Fehlercode, nach dem sich das Frontend richtet
 * @param errors Fehler je Feld
 */
public record Problem(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        ProblemCode code,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<FieldError> errors) {

    /**
     * Fehler in einem Feld der Eingabe.
     *
     * @param field Pfad des Feldes, z. B. {@code birthday.month} oder {@code occasionIds[0]}
     * @param code Art des Fehlers
     * @param message neutraler Text
     */
    public record FieldError(String field, FieldErrorCode code, String message) {

        /** Feldfehler mit dem Standardtext des Codes. */
        public static FieldError of(String field, FieldErrorCode code) {
            return new FieldError(field, code, code.message());
        }
    }

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    public Problem {
        errors = errors == null ? null : List.copyOf(errors);
    }

    /** Fehler ohne Feldliste. */
    public static Problem of(ProblemCode code, String instance) {
        return new Problem(code.type(), code.title(), code.status(), null, instance, code, null);
    }

    /** Eingabefehler ({@code VALIDATION_FAILED}) mit den Fehlern je Feld. */
    public static Problem validation(String instance, List<FieldError> errors) {
        ProblemCode code = ProblemCode.VALIDATION_FAILED;
        return new Problem(code.type(), code.title(), code.status(), null, instance, code, errors);
    }

    /** Antwort mit dem Status des Codes und {@code Content-Type: application/problem+json}. */
    public ResponseEntity<Object> toResponse() {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(this);
    }
}
