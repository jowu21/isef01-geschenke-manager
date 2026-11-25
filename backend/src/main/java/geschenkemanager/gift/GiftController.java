// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Einträge des eigenen Kontos ({@code /gifts} in {@code openapi.yaml}) und ihre Aufgaben. Der Body kommt als JSON-Baum
 * an, geprüft wird in {@link GiftService} und {@link TaskService}.
 */
@RestController
@RequestMapping("/gifts")
public class GiftController {

    private final GiftService gifts;
    private final TaskService tasks;

    GiftController(GiftService gifts, TaskService tasks) {
        this.gifts = gifts;
        this.tasks = tasks;
    }

    @GetMapping
    Items<Gift> list(
            @AuthenticationPrincipal AccountPrincipal principal, @RequestParam(required = false) String personId) {
        return new Items<>(gifts.list(principal.accountId(), personId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Gift create(@AuthenticationPrincipal AccountPrincipal principal, @RequestBody JsonNode body) {
        return gifts.create(principal.accountId(), body);
    }

    @GetMapping("/{giftId}")
    Gift get(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID giftId) {
        return gifts.get(principal.accountId(), giftId);
    }

    @PutMapping("/{giftId}")
    Gift update(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID giftId,
            @RequestBody JsonNode body) {
        return gifts.update(principal.accountId(), giftId, body);
    }

    @DeleteMapping("/{giftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID giftId) {
        gifts.delete(principal.accountId(), giftId);
    }

    @PostMapping("/{giftId}/convert")
    Gift convert(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID giftId,
            @RequestBody JsonNode body) {
        return gifts.convert(principal.accountId(), giftId, body);
    }

    @PostMapping("/{giftId}/give")
    Gift give(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID giftId,
            @RequestBody JsonNode body) {
        return gifts.give(principal.accountId(), giftId, body);
    }

    @PostMapping("/{giftId}/revert")
    Gift revert(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID giftId) {
        return gifts.revert(principal.accountId(), giftId);
    }

    // ---------------------------------------------------------------- Aufgaben

    @PostMapping("/{giftId}/tasks")
    Gift addTask(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID giftId,
            @RequestBody JsonNode body) {
        return tasks.add(principal.accountId(), giftId, body);
    }

    @PutMapping("/{giftId}/tasks/{taskId}")
    Gift updateTask(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable UUID giftId,
            @PathVariable UUID taskId,
            @RequestBody JsonNode body) {
        return tasks.update(principal.accountId(), giftId, taskId, body);
    }

    @DeleteMapping("/{giftId}/tasks/{taskId}")
    Gift deleteTask(
            @AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID giftId, @PathVariable UUID taskId) {
        return tasks.delete(principal.accountId(), giftId, taskId);
    }
}
