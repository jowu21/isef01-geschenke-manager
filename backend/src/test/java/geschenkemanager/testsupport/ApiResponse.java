// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.net.http.HttpHeaders;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Antwort der API, wie sie beim {@link ApiClient} ankommt: Status, Header und Body als Text. */
public record ApiResponse(int status, HttpHeaders headers, String body) {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Body als JSON-Baum; schlägt fehl, wenn der Body kein JSON ist. */
    public JsonNode json() {
        return JSON.readTree(body);
    }

    /** Erster Wert eines Headers, falls vorhanden. */
    public Optional<String> header(String name) {
        return headers.firstValue(name);
    }

    @Override
    public String toString() {
        return "HTTP " + status + " " + body;
    }
}
