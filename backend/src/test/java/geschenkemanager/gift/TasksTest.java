// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Aufgaben: {@code POST /gifts/{id}/tasks}, {@code PUT} und {@code DELETE /gifts/{id}/tasks/{taskId}} (E4.2, ENT-01).
 * Jede Aktion antwortet mit dem ganzen Eintrag. Der Status eines Geschenks folgt aus den Aufgaben: mindestens eine
 * und alle erledigt → {@code READY}, sonst {@code IN_PROGRESS}. Abhaken an Ideen → 409 {@code TASK_NOT_CHECKABLE};
 * jede Änderung an {@code GIVEN} → 409 {@code GIFT_GIVEN}. Reihenfolge = Reihenfolge des Anlegens.
 */
@IntegrationTest
@DisplayName("Aufgaben: anlegen, ändern, abhaken, löschen")
class TasksTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- anlegen

    @Test
    @DisplayName("E4.2: Aufgaben an einer Idee anlegen → neue Aufgabe offen, hinten angehängt; Antwort ist der ganze"
            + " Eintrag")
    void addTasksToIdeaInOrder() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        ok(addTask(anna, id(idea), "Zeta"), "Aufgabe");
        ok(addTask(anna, id(idea), "Alpha"), "Aufgabe");
        JsonNode gift = ok(addTask(anna, id(idea), "Mitte"), "Aufgabe");

        assertThat(taskTexts(gift)).containsExactly(DEFAULT_TASK, "Zeta", "Alpha", "Mitte");
        assertThat(taskDone(gift)).containsOnly(false);
        assertThat(gift.path("status").asString()).isEqualTo("IDEA");
        assertThat(getGift(anna, id(idea))).isEqualTo(gift);
        assertGiftSchema(gift);
    }

    @Test
    @DisplayName("Regel Backend: Text einer Aufgabe ändern verschiebt sie nicht (Reihenfolge = Anlegen)")
    void updateKeepsPosition() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        idea = ok(addTask(anna, id(idea), "Zweite"), "Aufgabe");

        JsonNode gift = ok(updateTask(anna, id(idea), taskId(idea, 0), "Bestellen", false), "ändern");

        assertThat(taskTexts(gift)).containsExactly("Bestellen", "Zweite");
        assertThat(taskId(gift, 0)).isEqualTo(taskId(idea, 0));
    }

    // ---------------------------------------------------------------- abgeleiteter Status

    @Test
    @DisplayName("E4.2, ENT-01: alle Aufgaben abgehakt → READY; eine wieder offen → IN_PROGRESS")
    void checkAllMakesReady() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        gift = ok(addTask(anna, id(gift), "Einpacken"), "Aufgabe");

        gift = ok(updateTask(anna, id(gift), taskId(gift, 0), DEFAULT_TASK, true), "abhaken");
        assertThat(gift.path("status").asString()).as("eine von zwei erledigt").isEqualTo("IN_PROGRESS");
        gift = ok(updateTask(anna, id(gift), taskId(gift, 1), "Einpacken", true), "abhaken");
        assertThat(gift.path("status").asString()).isEqualTo("READY");
        gift = ok(updateTask(anna, id(gift), taskId(gift, 0), DEFAULT_TASK, false), "wieder öffnen");
        assertThat(gift.path("status").asString()).isEqualTo("IN_PROGRESS");
    }

    @Test
    @DisplayName("ENT-01: READY und neue Aufgabe → IN_PROGRESS")
    void newTaskOnReadyMakesInProgress() {
        JsonNode gift = giftInStatus(anna, "READY");

        JsonNode after = ok(addTask(anna, id(gift), "Karte schreiben"), "Aufgabe");

        assertThat(after.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(taskDone(after)).containsExactly(true, false);
    }

    @Test
    @DisplayName("ENT-01: einzige offene Aufgabe löschen, die übrigen erledigt → READY")
    void deleteOpenTaskMakesReady() {
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));
        gift = ok(addTask(anna, id(gift), "Einpacken"), "Aufgabe");
        gift = ok(updateTask(anna, id(gift), taskId(gift, 0), DEFAULT_TASK, true), "abhaken");

        JsonNode after = ok(deleteTask(anna, id(gift), taskId(gift, 1)), "löschen");

        assertThat(after.path("status").asString()).isEqualTo("READY");
    }

    @Test
    @DisplayName("Vertrag deleteTask, ENT-01: letzte Aufgabe eines Geschenks löschen → leere Liste, IN_PROGRESS"
            + " (nicht READY: mindestens eine Aufgabe nötig)")
    void deleteLastTaskOfGift() {
        JsonNode gift = giftInStatus(anna, "READY");

        JsonNode after = ok(deleteTask(anna, id(gift), taskId(gift, 0)), "löschen");

        assertEmptyList(after.path("tasks"));
        assertThat(after.path("status").asString()).isEqualTo("IN_PROGRESS");
    }

    @Test
    @DisplayName("Vertrag deleteTask, ENT-01: letzte Aufgabe einer Idee löschen → „Besorgen“ neu angelegt (neue ID)")
    void deleteLastTaskOfIdea() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        idea = ok(updateTask(anna, id(idea), taskId(idea, 0), "Selbst basteln", false), "ändern");

        JsonNode after = ok(deleteTask(anna, id(idea), taskId(idea, 0)), "löschen");

        assertThat(taskTexts(after)).containsExactly(DEFAULT_TASK);
        assertThat(taskDone(after)).containsExactly(false);
        assertThat(taskId(after, 0)).isNotEqualTo(taskId(idea, 0));
        assertThat(after.path("status").asString()).isEqualTo("IDEA");
    }

    @Test
    @DisplayName("ENT-01: eine von zwei Aufgaben einer Idee löschen → kein „Besorgen“ dazu")
    void deleteOneOfTwoTasksOfIdea() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        idea = ok(addTask(anna, id(idea), "Einpacken"), "Aufgabe");

        JsonNode after = ok(deleteTask(anna, id(idea), taskId(idea, 0)), "löschen");

        assertThat(taskTexts(after)).containsExactly("Einpacken");
    }

    // ---------------------------------------------------------------- verbotene Übergänge

    @Test
    @DisplayName("Vertrag updateTask TASK_NOT_CHECKABLE: done=true an einer Idee → 409, unverändert;"
            + " done=false mit neuem Text geht")
    void checkingAtIdeaIsNotAllowed() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertProblem(updateTask(anna, id(idea), taskId(idea, 0), DEFAULT_TASK, true), 409, "TASK_NOT_CHECKABLE");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
        assertThat(taskTexts(ok(updateTask(anna, id(idea), taskId(idea, 0), "Bestellen", false), "ändern")))
                .containsExactly("Bestellen");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"anlegen", "ändern", "löschen"})
    @DisplayName("Vertrag GIFT_GIVEN: Aufgaben an einem vergangenen Geschenk anlegen, ändern, löschen → 409,"
            + " unverändert")
    void givenGiftIsLocked(String action) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        String taskId = taskId(idea, 0);
        JsonNode given = ok(give(anna, id(idea), "2026-11-21"), "verschenken");

        ApiResponse response = switch (action) {
            case "anlegen" -> addTask(anna, id(given), "Danke sagen");
            case "ändern" -> updateTask(anna, id(given), taskId, "Neu", false);
            case "löschen" -> deleteTask(anna, id(given), taskId);
            default -> throw new IllegalArgumentException(action);
        };

        assertProblem(response, 409, "GIFT_GIVEN");
        assertThat(getGift(anna, id(given))).isEqualTo(given);
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: leerer Text an GIVEN bzw. an Idee mit done=true → 400 vor 409")
    void validationBeforeConflict() {
        JsonNode given = giftInStatus(anna, "GIVEN");
        JsonNode idea = giftInStatus(anna, "IDEA");

        assertFieldError(addTask(anna, id(given), ""), "text", "REQUIRED");
        assertFieldError(updateTask(anna, id(idea), taskId(idea, 0), "", true), "text", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag updateTask: done=true an GIVEN → 409 GIFT_GIVEN (nicht TASK_NOT_CHECKABLE, das gilt nur für"
            + " Ideen)")
    void givenWinsOverCheckable() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        String taskId = taskId(idea, 0);
        JsonNode given = ok(give(anna, id(idea), "2026-11-21"), "verschenken");

        assertProblem(updateTask(anna, id(given), taskId, DEFAULT_TASK, true), 409, "GIFT_GIVEN");
    }

    // ---------------------------------------------------------------- Eingabefehler

    @ParameterizedTest(name = "Body {0}")
    @ValueSource(strings = {"{}", "{\"text\": null}", "{\"text\": \"   \"}"})
    @DisplayName("Vertrag TaskCreate (text Pflicht): fehlt, null oder leer → 400 REQUIRED, keine Aufgabe")
    void createTextRequired(String body) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertFieldError(anna.post(tasksPath(id(idea)), body), "text", "REQUIRED");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            {"done": false}               | text | REQUIRED
            {"text": "X"}                 | done | REQUIRED
            {"text": "X", "done": null}   | done | REQUIRED
            {"text": "X", "done": "true"} | done | MALFORMED
            """)
    @DisplayName("Vertrag TaskUpdate (text und done Pflicht): fehlt oder null → REQUIRED, falscher Typ → MALFORMED")
    void updateRequiredFields(String body, String field, String code) {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");

        assertFieldError(anna.put(taskPath(id(gift), taskId(gift, 0)), body), field, code);
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("Vertrag TaskCreate maxLength: Text 201 → TOO_LONG; 200 erlaubt; getrimmt wie andere Texte")
    void textLength() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertFieldError(addTask(anna, id(idea), "x".repeat(201)), "text", "TOO_LONG");
        JsonNode gift = ok(addTask(anna, id(idea), "  " + "x".repeat(200) + "  "), "Aufgabe");
        assertThat(taskTexts(gift).get(1)).hasSize(200);
    }

    // ---------------------------------------------------------------- fremde und unbekannte IDs

    @Test
    @DisplayName("Vertrag NOT_FOUND: Aufgabe eines anderen Eintrags (desselben Kontos) → 404 bei ändern und löschen;"
            + " beide Einträge unverändert")
    void taskOfOtherGift() {
        String person = personWithoutBirthday(anna, "Max");
        JsonNode first = createIdea(anna, person, "Buch");
        JsonNode second = createIdea(anna, person, "Schal");

        assertProblem(updateTask(anna, id(first), taskId(second, 0), "Neu", false), 404, "NOT_FOUND");
        assertProblem(deleteTask(anna, id(first), taskId(second, 0)), 404, "NOT_FOUND");
        assertThat(getGift(anna, id(first))).isEqualTo(first);
        assertThat(getGift(anna, id(second))).isEqualTo(second);
    }

    @Test
    @DisplayName("QZ-08, Vertrag NOT_FOUND: Eintrag eines anderen Kontos → 404 für alle drei Aktionen, auch mit"
            + " ungültigem Body (404 vor 400)")
    void giftOfOtherAccount() {
        JsonNode bertsGift = giftInStatus(bert, "IN_PROGRESS");
        String taskId = taskId(bertsGift, 0);

        assertProblem(addTask(anna, id(bertsGift), ""), 404, "NOT_FOUND");
        assertProblem(updateTask(anna, id(bertsGift), taskId, "Neu", true), 404, "NOT_FOUND");
        assertProblem(deleteTask(anna, id(bertsGift), taskId), 404, "NOT_FOUND");
        assertThat(getGift(bert, id(bertsGift))).isEqualTo(bertsGift);
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: unbekannte taskId an einem vergangenen Geschenk → 404 vor 409"
            + " GIFT_GIVEN")
    void unknownTaskOfGivenGift() {
        JsonNode given = giftInStatus(anna, "GIVEN");
        String unknown = UUID.randomUUID().toString();

        assertProblem(updateTask(anna, id(given), unknown, "Neu", false), 404, "NOT_FOUND");
        assertProblem(deleteTask(anna, id(given), unknown), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Regel Backend: unbekannte Aufgabe oder keine UUID als taskId → 404")
    void unknownTask() {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");

        assertProblem(updateTask(anna, id(gift), UUID.randomUUID().toString(), "X", false), 404, "NOT_FOUND");
        assertProblem(deleteTask(anna, id(gift), "keine-uuid"), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Vertrag deleteTask: zweimal löschen → beim zweiten Mal 404")
    void deleteTwice() {
        JsonNode gift = giftInStatus(anna, "IN_PROGRESS");
        String taskId = taskId(gift, 0);

        ok(deleteTask(anna, id(gift), taskId), "löschen");

        assertProblem(deleteTask(anna, id(gift), taskId), 404, "NOT_FOUND");
    }
}
