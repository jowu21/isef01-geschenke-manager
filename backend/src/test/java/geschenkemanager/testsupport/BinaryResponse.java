// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.net.http.HttpHeaders;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Antwort mit Bytes statt Text, z. B. ein Bild aus {@link ApiClient#getImage(String)}. Fehlerantworten lassen sich
 * mit {@link #asText()} wie gewohnt mit {@link ProblemAssertions} prüfen.
 */
public record BinaryResponse(int status, HttpHeaders headers, byte[] body) {

    /** Erster Wert eines Headers, falls vorhanden. */
    public Optional<String> header(String name) {
        return headers.firstValue(name);
    }

    /** Dieselbe Antwort mit dem Body als Text (UTF-8), für Fehlerantworten im Format {@code Problem}. */
    public ApiResponse asText() {
        return new ApiResponse(status, headers, new String(body, StandardCharsets.UTF_8));
    }

    @Override
    public String toString() {
        return "HTTP " + status + " (" + body.length + " Byte)";
    }
}
