// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import geschenkemanager.account.AccountPrincipal;
import geschenkemanager.common.Items;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Anlässe des eigenen Kontos ({@code /occasions} in {@code openapi.yaml}): feste (E3.1) und eigene (E3.2), dazu die
 * Zuweisung von Personen (E3.3). Der Body kommt als JSON-Baum an, geprüft wird im {@link OccasionService}.
 */
@RestController
@RequestMapping("/occasions")
public class OccasionController {

    private final OccasionService occasions;

    OccasionController(OccasionService occasions) {
        this.occasions = occasions;
    }

    @GetMapping
    Items<OccasionResponse> list(@AuthenticationPrincipal AccountPrincipal principal) {
        return new Items<>(occasions.list(principal.accountId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OccasionResponse create(@AuthenticationPrincipal AccountPrincipal principal, @RequestBody JsonNode body) {
        return occasions.create(principal.accountId(), body);
    }

    @GetMapping("/{occasionId}")
    OccasionResponse get(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID occasionId) {
        return occasions.get(principal.accountId(), occasionId);
    }

    @PutMapping("/{occasionId}")
    OccasionResponse update(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID occasionId,
            @RequestBody JsonNode body) {
        return occasions.update(principal.accountId(), occasionId, body);
    }

    @DeleteMapping("/{occasionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID occasionId) {
        occasions.delete(principal.accountId(), occasionId);
    }

    @PutMapping("/{occasionId}/persons")
    OccasionResponse setPersons(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID occasionId,
            @RequestBody JsonNode body) {
        return occasions.setPersons(principal.accountId(), occasionId, body);
    }
}
