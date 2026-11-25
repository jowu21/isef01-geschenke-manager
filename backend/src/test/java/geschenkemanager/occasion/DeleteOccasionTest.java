// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import geschenkemanager.testsupport.PersonBody;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Anlässe: {@code DELETE /occasions/{id}} (E3.2; Vertrag deleteOccasion): Geschenke ({@code IN_PROGRESS},
 * {@code READY}) des Anlasses werden wieder Ideen wie bei {@code revert}, Ideen verlieren „geplant für“, vergangene
 * Geschenke behalten den Namen als {@code occasionName}. Feste Anlässe → 409 {@code FIXED_OCCASION}.
 */
@IntegrationTest
@DisplayName("Anlässe: löschen")
class DeleteOccasionTest extends GiftApiTestBase {

    @Test
    @DisplayName("E3.2, Vertrag deleteOccasion: 204 ohne Body, danach 404 und nicht mehr in der Liste; zweites"
            + " Löschen → 404")
    void deleteTwice() {
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");

        ApiResponse response = anna.delete(occasionPath(id));

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        assertProblem(anna.get(occasionPath(id)), 404, "NOT_FOUND");
        assertThat(customOccasions(anna)).isEmpty();
        assertProblem(anna.delete(occasionPath(id)), 404, "NOT_FOUND");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"BIRTHDAY", "CHRISTMAS"})
    @DisplayName("Vertrag deleteOccasion FIXED_OCCASION: fester Anlass → 409, bleibt mit Zuweisungen erhalten")
    void fixedOccasionCannotBeDeleted(String kind) {
        String person = createPerson(
                        anna,
                        PersonBody.create("Max", "Bruder")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();
        String id = id(occasion(anna, kind));

        assertProblem(anna.delete(occasionPath(id)), 409, "FIXED_OCCASION");
        assertThat(strings(getOccasion(anna, id).path("personIds"))).containsExactly(person);
    }

    @Test
    @DisplayName("QZ-08, Vertrag deleteOccasion NOT_FOUND: Anlass eines anderen Kontos → 404, bleibt bei bert")
    void otherAccount() {
        String id = createOccasion(bert, "Berts Anlass", "2026-12-18", "ONCE");

        assertProblem(anna.delete(occasionPath(id)), 404, "NOT_FOUND");
        assertThat(customOccasions(bert)).extracting(o -> id(o)).containsExactly(id);
    }

    @Test
    @DisplayName("Vertrag deleteOccasion: IN_PROGRESS und READY werden Ideen ohne Anlass; Aufgaben bleiben in"
            + " Reihenfolge und sind wieder offen")
    void giftsBecomeIdeas() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode inProgress = inProgressGift(anna, person, "Schal", id);
        inProgress = ok(addTask(anna, id(inProgress), "Einpacken"), "Aufgabe");
        inProgress = ok(updateTask(anna, id(inProgress), taskId(inProgress, 1), "Einpacken", true), "abhaken");
        JsonNode ready = readyGift(anna, person, "Buch", id);

        assertThat(anna.delete(occasionPath(id)).status()).isEqualTo(204);

        for (JsonNode before : List.of(inProgress, ready)) {
            JsonNode after = getGift(anna, id(before));
            assertThat(after.path("status").asString()).as("%s", after).isEqualTo("IDEA");
            assertNullField(after, "occasionId");
            assertNullField(after, "occasionName");
            assertNullField(after, "plannedDate");
            assertThat(taskTexts(after)).isEqualTo(taskTexts(before));
            assertThat(taskDone(after)).as("Aufgaben wieder offen").containsOnly(false);
        }
    }

    @Test
    @DisplayName("Vertrag deleteOccasion (wie revert), ENT-01: Geschenk ohne Aufgaben wird Idee mit genau einer"
            + " offenen Aufgabe „Besorgen“")
    void giftWithoutTasksGetsDefaultTask() {
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Schal", id);
        gift = ok(deleteTask(anna, id(gift), taskId(gift, 0)), "Aufgabe löschen");
        assertEmptyList(gift.path("tasks"));

        anna.delete(occasionPath(id));

        JsonNode after = getGift(anna, id(gift));
        assertThat(after.path("status").asString()).isEqualTo("IDEA");
        assertThat(taskTexts(after)).containsExactly(DEFAULT_TASK);
        assertThat(taskDone(after)).containsExactly(false);
    }

    @Test
    @DisplayName("Vertrag deleteOccasion: Ideen verlieren „geplant für“; Ideen für einen anderen Anlass bleiben")
    void ideasLosePlannedFor() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode planned = createIdea(anna, person, "Buch", id);
        JsonNode other = createIdea(anna, person, "Socken", christmasId(anna));

        anna.delete(occasionPath(id));

        JsonNode after = getGift(anna, id(planned));
        assertThat(after.path("status").asString()).isEqualTo("IDEA");
        assertNullField(after, "occasionId");
        assertNullField(after, "plannedDate");
        assertThat(taskTexts(after)).containsExactly(DEFAULT_TASK);
        assertThat(getGift(anna, id(other))).isEqualTo(other);
    }

    @Test
    @DisplayName("Vertrag Gift occasionName: vergangenes Geschenk behält nach dem Löschen den (zuletzt umbenannten)"
            + " Namen des Anlasses; occasionId wird null, givenDate und Reaktion bleiben")
    void givenKeepsOccasionNameAfterRename() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2025-12-18", "ONCE");
        JsonNode given = createGift(
                anna,
                GiftBody.create(person, "Tasse")
                        .occasionId(id)
                        .givenDate("2025-12-18")
                        .reaction(4));
        anna.put(
                occasionPath(id),
                OccasionBody.of("Julklapp", "2025-12-18", "ONCE").toMap());

        anna.delete(occasionPath(id));

        JsonNode after = getGift(anna, id(given));
        assertThat(after.path("status").asString()).isEqualTo("GIVEN");
        assertNullField(after, "occasionId");
        assertThat(after.path("occasionName").asString()).isEqualTo("Julklapp");
        assertThat(after.path("givenDate").asString()).isEqualTo("2025-12-18");
        assertThat(after.path("reaction").asInt()).isEqualTo(4);
    }

    @Test
    @DisplayName("E3.4, QZ-06: Zuweisungen von Personen verschwinden mit dem Anlass")
    void assignmentsDisappear() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        setOccasionPersons(anna, id, List.of(person));

        anna.delete(occasionPath(id));

        assertThat(strings(anna.get(PERSONS + "/" + person).json().path("occasionIds")))
                .doesNotContain(id);
    }
}
