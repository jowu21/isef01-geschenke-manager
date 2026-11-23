// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Liest einen JSON-Body in zwei Schritten: Der Controller bekommt ihn zuerst als Baum ({@link JsonNode}) und kann
 * daran sehen, ob ein Schlüssel <em>fehlt</em> oder ausdrücklich {@code null} ist; nach der Umwandlung in ein
 * Java-Objekt ließe sich das nicht mehr unterscheiden. {@link #read(JsonNode, Class)} wandelt den Baum danach mit
 * denselben strengen Regeln um wie bei jedem anderen Endpunkt ({@link JsonConfiguration}).
 */
@Component
public class JsonBodies {

    private final JsonMapper json;

    JsonBodies(JsonMapper json) {
        this.json = json;
    }

    /**
     * Wandelt den Baum in ein Objekt um. Passt ein Feld nicht (falscher Typ, falsches Format, Zahl zu groß), ist das
     * ein Feldfehler {@code MALFORMED}; ist der Body als Ganzes kein Objekt, ist die Anfrage nicht lesbar.
     */
    public <T> T read(JsonNode body, Class<T> type) {
        if (!body.isObject()) {
            throw ApiException.of(ProblemCode.MALFORMED_REQUEST);
        }
        try {
            return json.treeToValue(body, type);
        } catch (JacksonException e) {
            throw malformedField(e)
                    .map(field -> ApiException.validation(field, FieldErrorCode.MALFORMED))
                    .orElseGet(() -> ApiException.of(ProblemCode.MALFORMED_REQUEST));
        }
    }

    /**
     * Das Feld, dessen Wert sich nicht umwandeln ließ, z. B. {@code inner.value} oder {@code refs[1]}; leer, wenn der
     * Fehler kein einzelnes Feld betrifft (kein gültiges JSON, kein Objekt an der Wurzel).
     */
    static Optional<String> malformedField(Throwable cause) {
        boolean wrongValue = cause instanceof MismatchedInputException || cause instanceof InputCoercionException;
        if (!wrongValue) {
            return Optional.empty();
        }
        List<JacksonException.Reference> references = ((JacksonException) cause).getPath();
        if (references.isEmpty()) {
            return Optional.empty();
        }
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
        return Optional.of(path.toString());
    }
}
