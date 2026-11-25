// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Einträge: {@code POST /gifts/{id}/revert} (E9.2, COULD: Geschenk → Idee). Nur aus {@code IN_PROGRESS}/{@code READY},
 * sonst 409 {@code INVALID_TRANSITION}. Der Anlass wird gelöst, erledigte Aufgaben werden zurückgesetzt; ist keine
 * Aufgabe da, entsteht „Besorgen“.
 */
@IntegrationTest
@DisplayName("Einträge: zurück zur Idee")
class RevertGiftTest extends GiftApiTestBase {

    @Test
    @DisplayName("E9.2: READY → IDEA ohne Anlass und plannedDate; Aufgaben bleiben (IDs, Reihenfolge), alle wieder"
            + " offen")
    void revertReady() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        gift = ok(addTask(anna, id(gift), "Einpacken"), "Aufgabe");
        for (int i = 0; i < 2; i++) {
            gift = ok(
                    updateTask(anna, id(gift), taskId(gift, i), taskTexts(gift).get(i), true), "abhaken");
        }
        assertThat(gift.path("status").asString()).isEqualTo("READY");

        JsonNode idea = ok(revert(anna, id(gift)), "zurück");

        assertThat(idea.path("status").asString()).isEqualTo("IDEA");
        assertNullField(idea, "occasionId");
        assertNullField(idea, "occasionName");
        assertNullField(idea, "plannedDate");
        assertThat(taskTexts(idea)).containsExactly(DEFAULT_TASK, "Einpacken");
        assertThat(taskId(idea, 0)).isEqualTo(taskId(gift, 0));
        assertThat(taskId(idea, 1)).isEqualTo(taskId(gift, 1));
        assertThat(taskDone(idea)).containsExactly(false, false);
        assertThat(getGift(anna, id(gift))).isEqualTo(idea);
        assertGiftSchema(idea);
    }

    @Test
    @DisplayName("Vertrag revertGift, ENT-01: IN_PROGRESS ohne Aufgaben → Idee mit neuer Aufgabe „Besorgen“")
    void revertWithoutTasksCreatesDefaultTask() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        gift = ok(deleteTask(anna, id(gift), taskId(gift, 0)), "Aufgabe löschen");
        assertEmptyList(gift.path("tasks"));

        JsonNode idea = ok(revert(anna, id(gift)), "zurück");

        assertThat(taskTexts(idea)).containsExactly(DEFAULT_TASK);
        assertThat(taskDone(idea)).containsExactly(false);
    }

    @Test
    @DisplayName("Vertrag revertGift: auch wenn der einmalige Anlass inzwischen vorbei ist → 200")
    void revertAfterOnceOccasionPassed() {
        String once = createOccasion(anna, "Feier", "2026-11-28", "ONCE");
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", once);
        clock.setToday(LocalDate.of(2026, 11, 29));

        assertThat(ok(revert(anna, id(gift)), "zurück").path("status").asString())
                .isEqualTo("IDEA");
    }

    @ParameterizedTest(name = "aus {0}")
    @ValueSource(strings = {"IDEA", "GIVEN"})
    @DisplayName("Vertrag revertGift INVALID_TRANSITION: aus IDEA und GIVEN → 409, unverändert")
    void onlyFromGift(String status) {
        JsonNode gift = giftInStatus(anna, status);

        assertProblem(revert(anna, id(gift)), 409, "INVALID_TRANSITION");
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("QZ-08, Vertrag revertGift NOT_FOUND: Eintrag eines anderen Kontos oder unbekannt → 404")
    void notFound() {
        JsonNode bertsGift = giftInStatus(bert, "IN_PROGRESS");

        assertProblem(revert(anna, id(bertsGift)), 404, "NOT_FOUND");
        assertProblem(revert(anna, UUID.randomUUID().toString()), 404, "NOT_FOUND");
        assertThat(getGift(bert, id(bertsGift))).isEqualTo(bertsGift);
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: ohne Token → 403, bleibt Geschenk")
    void withoutCsrfToken() {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");
        anna.useNoCsrfToken();

        assertProblem(revert(anna, id(gift)), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }
}
