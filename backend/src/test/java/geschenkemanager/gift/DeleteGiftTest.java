// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Einträge: {@code DELETE /gifts/{id}} (Vertrag deleteGift: löscht Aufgaben mit; QZ-06: keine verwaisten Datensätze).
 * Bilder und Teilen-Links folgen in späteren Pull Requests.
 */
@IntegrationTest
@DisplayName("Einträge: löschen")
class DeleteGiftTest extends GiftApiTestBase {

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"IDEA", "IN_PROGRESS", "READY", "GIVEN"})
    @DisplayName("Vertrag deleteGift, QZ-06: jeder Status → 204 ohne Body, danach 404, nicht in der Liste, keine"
            + " Aufgaben übrig; zweites Löschen → 404")
    void deleteInEveryStatus(String status) {
        JsonNode gift = ok(addTask(anna, id(giftInStatus(anna, "IDEA")), "Einpacken"), "Aufgabe");
        gift = switch (status) {
            case "IDEA" -> gift;
            case "IN_PROGRESS" -> ok(convert(anna, id(gift), christmasId(anna)), "umwandeln");
            case "READY" -> {
                JsonNode converted = ok(convert(anna, id(gift), christmasId(anna)), "umwandeln");
                ok(updateTask(anna, id(converted), taskId(converted, 0), DEFAULT_TASK, true), "abhaken");
                yield ok(updateTask(anna, id(converted), taskId(converted, 1), "Einpacken", true), "abhaken");
            }
            case "GIVEN" -> ok(give(anna, id(gift), "2026-11-21"), "verschenken");
            default -> throw new IllegalArgumentException(status);
        };
        assertThat(gift.path("status").asString()).isEqualTo(status);

        ApiResponse response = anna.delete(giftPath(id(gift)));

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        assertProblem(anna.get(giftPath(id(gift))), 404, "NOT_FOUND");
        assertThat(listGifts(anna)).isEmpty();
        assertThat(countRows("task", "gift_id", id(gift)))
                .as("Aufgaben gelöscht")
                .isZero();
        assertProblem(anna.delete(giftPath(id(gift))), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("E1.2: andere Einträge derselben Person bleiben")
    void otherGiftsStay() {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode keep = createIdea(anna, person, "Bleibt");
        JsonNode delete = createIdea(anna, person, "Geht");

        anna.delete(giftPath(id(delete)));

        assertThat(listGifts(anna, person)).extracting(g -> id(g)).containsExactly(id(keep));
    }

    @Test
    @DisplayName("QZ-08, Vertrag deleteGift NOT_FOUND: Eintrag eines anderen Kontos → 404, bleibt bei bert")
    void otherAccount() {
        JsonNode bertsGift = giftInStatus(bert, "IDEA");

        assertProblem(anna.delete(giftPath(id(bertsGift))), 404, "NOT_FOUND");
        assertThat(getGift(bert, id(bertsGift))).isEqualTo(bertsGift);
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: löschen ohne Token → 403, Eintrag bleibt")
    void withoutCsrfToken() {
        JsonNode gift = giftInStatus(anna, "IDEA");
        anna.useNoCsrfToken();

        assertProblem(anna.delete(giftPath(id(gift))), 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }
}
