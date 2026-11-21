// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpunkte nur für Tests: Sie prüfen Fehlerwege, die kein fachlicher Endpunkt gezielt auslösen kann – Eingaben, die
 * mit Annotationen geprüft werden, mit Feldern jeden Typs ({@link #ECHO}), und einen unerwarteten Fehler ({@link #BOOM}).
 *
 * <p>Die Pfade stehen hier <b>ohne</b> {@code /api/v1}: Die Anwendung setzt das Präfix in Spring MVC für die
 * Controller ihres Pakets, also auch für diesen. Erreichbar sind sie unter {@code /api/v1/_test/...}; der Vertragstest
 * übergeht dieses Präfix. Wie alle Endpunkte verlangen sie eine Anmeldung.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestEndpoints {

    /** Adressen der Test-Endpunkte (mit Präfix). */
    public static final String ECHO = ApiClient.API + "/_test/echo";

    public static final String BOOM = ApiClient.API + "/_test/boom";

    /** Wird im Fehlerfall geworfen; die Meldung darf nie in der Antwort erscheinen. */
    public static final String SECRET_MESSAGE = "geheim: org.example.InternalDetail";

    /** Eingabe mit Text, Ganzzahl, Datum, UUID und einer Liste von UUIDs. */
    public record EchoRequest(
            @NotBlank @Size(max = 20) String name, Integer rating, LocalDate date, UUID ref, List<UUID> refs) {}

    /** Antwort: der Name aus der Eingabe. */
    public record EchoResponse(String name) {}

    @RestController
    @RequestMapping("/_test")
    static class Controller {

        @PostMapping("/echo")
        EchoResponse echo(@Valid @RequestBody EchoRequest request) {
            return new EchoResponse(request.name());
        }

        @GetMapping("/boom")
        EchoResponse boom() {
            throw new IllegalStateException(SECRET_MESSAGE);
        }
    }
}
