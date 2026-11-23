// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.net.http.HttpHeaders;
import java.util.List;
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

    /** Alle {@code Set-Cookie}-Header dieser Antwort, zerlegt. */
    public List<SetCookie> setCookies() {
        return headers.allValues("Set-Cookie").stream().map(SetCookie::parse).toList();
    }

    /**
     * Der wirksame {@code Set-Cookie}-Header für ein Cookie, falls die Antwort es setzt: der <b>letzte</b> mit nicht
     * leerem Wert. Spring Security schreibt beim Wechsel eines Tokens zuerst ein Löschcookie ({@code XSRF-TOKEN=;
     * Max-Age=0}) und danach den neuen Wert; der Browser übernimmt den zuletzt gesetzten.
     */
    public Optional<SetCookie> setCookie(String name) {
        List<SetCookie> matching =
                setCookies().stream().filter(c -> c.name().equals(name)).toList();
        Optional<SetCookie> lastWithValue =
                matching.reversed().stream().filter(c -> !c.value().isEmpty()).findFirst();
        return lastWithValue.isPresent()
                ? lastWithValue
                : matching.reversed().stream().findFirst();
    }

    @Override
    public String toString() {
        return "HTTP " + status + " " + body;
    }
}
