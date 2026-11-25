// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import geschenkemanager.common.Problem.FieldError;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sammelt Fehler je Feld, damit eine Antwort alle Fehler der Eingabe auf einmal nennt. Je Feld zählt nur der erste:
 * Wer ein Pflichtfeld vergisst, bekommt „Pflichtfeld“ und nicht zusätzlich „falsches Format“.
 */
public final class FieldErrors {

    private final Map<String, FieldErrorCode> byField = new LinkedHashMap<>();

    /** Merkt den Fehler, sofern das Feld noch keinen hat. */
    public void add(String field, FieldErrorCode code) {
        byField.putIfAbsent(field, code);
    }

    /** Ob das Feld schon einen Fehler hat. */
    public boolean has(String field) {
        return byField.containsKey(field);
    }

    /** Anzahl der Felder mit Fehler. */
    public int count() {
        return byField.size();
    }

    /** Wirft {@code VALIDATION_FAILED} mit allen gesammelten Fehlern; ohne Fehler passiert nichts. */
    public void throwIfAny() {
        if (!byField.isEmpty()) {
            throw ApiException.validation(byField.entrySet().stream()
                    .map(entry -> FieldError.of(entry.getKey(), entry.getValue()))
                    .toList());
        }
    }
}
