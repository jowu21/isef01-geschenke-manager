// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import geschenkemanager.account.AccountPrincipal;
import geschenkemanager.common.Items;
import geschenkemanager.gift.Gift;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Vorschläge für eine Person ({@code /persons/{personId}/suggestions} in {@code openapi.yaml}). */
@RestController
@RequestMapping("/persons/{personId}/suggestions")
public class SuggestionController {

    private final SuggestionService suggestions;

    SuggestionController(SuggestionService suggestions) {
        this.suggestions = suggestions;
    }

    /** Erzeugt die Vorschläge; sie werden bei jedem Abruf neu berechnet. */
    @GetMapping
    Items<Suggestion> list(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID personId) {
        return new Items<>(suggestions.list(principal.accountId(), personId));
    }

    /** Übernimmt Vorschläge als Geschenkideen und antwortet mit den neu angelegten Ideen. */
    @PostMapping("/accept")
    Items<Gift> accept(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID personId,
            @RequestBody JsonNode body) {
        return new Items<>(suggestions.accept(principal.accountId(), personId, body));
    }
}
