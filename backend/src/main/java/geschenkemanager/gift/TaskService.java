// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.JsonInput;
import geschenkemanager.common.ProblemCode;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Aufgaben an einem Eintrag anlegen, ändern, abhaken und löschen (E4.2). Jede Aktion antwortet mit dem ganzen
 * Eintrag, weil sich mit den Aufgaben auch sein Status ändern kann (ENT-01).
 *
 * <p>Reihenfolge der Prüfung: 404 (Eintrag, dann Aufgabe) → 400 (Eingabe) → 409. An einem vergangenen Geschenk ist
 * nichts mehr änderbar ({@code GIFT_GIVEN}); an einer Idee lässt sich nichts abhaken ({@code TASK_NOT_CHECKABLE}).
 */
@Service
class TaskService {

    private final GiftService giftService;
    private final GiftRepository gifts;

    TaskService(GiftService giftService, GiftRepository gifts) {
        this.giftService = giftService;
        this.gifts = gifts;
    }

    /** Hängt eine offene Aufgabe hinten an. */
    @Transactional
    Gift add(UUID accountId, UUID giftId, JsonNode body) {
        GiftRepository.Row gift = giftService.lock(accountId, giftId);
        JsonInput input = new JsonInput(body);
        String text = input.text("text", 200, true, false);
        input.throwIfAny();

        requireNotGiven(gift);
        gifts.insertTask(giftId, text);
        return giftService.get(accountId, giftId);
    }

    /** Ändert Text und Erledigt einer Aufgabe; die Position bleibt. */
    @Transactional
    Gift update(UUID accountId, UUID giftId, UUID taskId, JsonNode body) {
        GiftRepository.Row gift = giftService.lock(accountId, giftId);
        requireTask(giftId, taskId);
        JsonInput input = new JsonInput(body);
        String text = input.text("text", 200, true, false);
        input.require("done");
        boolean done = input.bool("done");
        input.throwIfAny();

        requireNotGiven(gift);
        if (gift.phase() == Phase.IDEA && done) {
            throw ApiException.of(ProblemCode.TASK_NOT_CHECKABLE);
        }
        gifts.updateTask(taskId, text, done);
        return giftService.get(accountId, giftId);
    }

    /** Löscht eine Aufgabe. Hat eine Idee danach keine mehr, bekommt sie wieder „Besorgen“ (ENT-01). */
    @Transactional
    Gift delete(UUID accountId, UUID giftId, UUID taskId) {
        GiftRepository.Row gift = giftService.lock(accountId, giftId);
        requireTask(giftId, taskId);
        requireNotGiven(gift);
        gifts.deleteTask(taskId);
        if (gift.phase() == Phase.IDEA && gifts.countTasks(giftId) == 0) {
            gifts.insertTask(giftId, Task.DEFAULT_TEXT);
        }
        return giftService.get(accountId, giftId);
    }

    /** Die Aufgabe muss zu diesem Eintrag gehören, sonst 404 (auch bei einer Aufgabe eines anderen Eintrags). */
    private void requireTask(UUID giftId, UUID taskId) {
        if (gifts.findTask(giftId, taskId).isEmpty()) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
    }

    private static void requireNotGiven(GiftRepository.Row gift) {
        if (gift.phase() == Phase.GIVEN) {
            throw ApiException.of(ProblemCode.GIFT_GIVEN);
        }
    }
}
