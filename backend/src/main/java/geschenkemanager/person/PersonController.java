// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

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
 * Personen des eigenen Kontos ({@code /persons} in {@code openapi.yaml}).
 *
 * <p>Der Body kommt als JSON-Baum an und nicht gleich als Java-Objekt, weil beim Ändern ein fehlender Schlüssel ein
 * Fehler ist, ein ausdrückliches {@code null} dagegen „leeren“ bedeutet; geprüft wird im {@link PersonService}.
 */
@RestController
@RequestMapping("/persons")
public class PersonController {

    private final PersonService persons;

    PersonController(PersonService persons) {
        this.persons = persons;
    }

    @GetMapping
    Items<Person> list(@AuthenticationPrincipal AccountPrincipal principal) {
        return new Items<>(persons.list(principal.accountId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Person create(@AuthenticationPrincipal AccountPrincipal principal, @RequestBody JsonNode body) {
        return persons.create(principal.accountId(), body);
    }

    @GetMapping("/{personId}")
    Person get(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID personId) {
        return persons.get(principal.accountId(), personId);
    }

    @PutMapping("/{personId}")
    Person update(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID personId,
            @RequestBody JsonNode body) {
        return persons.update(principal.accountId(), personId, body);
    }

    @DeleteMapping("/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID personId) {
        persons.delete(principal.accountId(), personId);
    }
}
