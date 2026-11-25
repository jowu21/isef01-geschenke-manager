// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Anlässe: {@code GET /occasions/{id}} (auch feste) und {@code PUT /occasions/{id}} (E3.2: eigene bearbeiten; feste →
 * 409 {@code FIXED_OCCASION}). Ein einmaliger Anlass darf in die Vergangenheit verlegt werden, auch wenn Einträge
 * daran hängen; deren {@code plannedDate} wird dann {@code null}.
 */
@IntegrationTest
@DisplayName("Anlässe: lesen und ändern")
class UpdateOccasionTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- GET

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"BIRTHDAY", "CHRISTMAS"})
    @DisplayName("Vertrag getOccasion: auch feste Anlässe einzeln lesbar, gleich wie in der Liste")
    void getFixedOccasion(String kind) {
        JsonNode inList = occasion(anna, kind);

        assertThat(getOccasion(anna, id(inList))).isEqualTo(inList);
    }

    @Test
    @DisplayName("Vertrag getOccasion NOT_FOUND: unbekannte ID, keine UUID, Anlass eines anderen Kontos (fest und"
            + " eigen) → 404")
    void getNotFound() {
        String bertsCustom = createOccasion(bert, "Berts Anlass", "2026-12-18", "ONCE");

        assertProblem(anna.get(occasionPath(UUID.randomUUID().toString())), 404, "NOT_FOUND");
        assertProblem(anna.get(occasionPath("keine-uuid")), 404, "NOT_FOUND");
        assertProblem(anna.get(occasionPath(birthdayId(bert))), 404, "NOT_FOUND");
        assertProblem(anna.get(occasionPath(bertsCustom)), 404, "NOT_FOUND");
    }

    // ---------------------------------------------------------------- PUT

    @Test
    @DisplayName("E3.2: alle Felder ändern (jährlich → einmalig) → 200, nextDate neu berechnet, beim Laden gleich")
    void updateAllFields() {
        String id = createOccasion(anna, "Hochzeitstag", "2015-06-20", "YEARLY");

        ApiResponse response = anna.put(
                occasionPath(id),
                OccasionBody.of("Firmenfeier", "2026-12-04", "ONCE").toMap());

        JsonNode occasion = ok(response, "ändern");
        assertThat(occasion.path("name").asString()).isEqualTo("Firmenfeier");
        assertThat(occasion.path("date").asString()).isEqualTo("2026-12-04");
        assertThat(occasion.path("recurrence").asString()).isEqualTo("ONCE");
        assertThat(occasion.path("nextDate").asString()).isEqualTo("2026-12-04");
        assertThat(occasion.path("kind").asString()).isEqualTo("CUSTOM");
        assertThat(getOccasion(anna, id)).isEqualTo(occasion);
    }

    @Test
    @DisplayName("E3.4: PUT ändert die zugewiesenen Personen nicht (personIds im Body wird ignoriert)")
    void updateKeepsPersons() {
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        String person = personWithoutBirthday(anna, "Max");
        assertThat(setOccasionPersons(anna, id, List.of(person)).status()).isEqualTo(200);

        JsonNode occasion = ok(
                anna.put(
                        occasionPath(id),
                        OccasionBody.of("Wichteln neu", "2026-12-19", "ONCE")
                                .set("personIds", List.of())
                                .toMap()),
                "ändern");

        assertThat(strings(occasion.path("personIds"))).containsExactly(person);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"BIRTHDAY", "CHRISTMAS"})
    @DisplayName("Vertrag updateOccasion FIXED_OCCASION: fester Anlass → 409, unverändert")
    void fixedOccasionCannotBeChanged(String kind) {
        JsonNode before = occasion(anna, kind);

        assertProblem(
                anna.put(
                        occasionPath(id(before)),
                        OccasionBody.of("Neu", "2026-12-18", "YEARLY").toMap()),
                409,
                "FIXED_OCCASION");
        assertThat(getOccasion(anna, id(before))).isEqualTo(before);
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: fester Anlass mit ungültigem Body → 400 vor 409 FIXED_OCCASION")
    void fixedOccasionValidationFirst() {
        assertFieldError(
                anna.put(
                        occasionPath(christmasId(anna)),
                        OccasionBody.of("", "2026-12-18", "YEARLY").toMap()),
                "name",
                "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag updateOccasion NOT_FOUND: Anlass eines anderen Kontos → 404, auch mit ungültigem Body"
            + " (404 vor 400); bei bert unverändert")
    void otherAccount() {
        String id = createOccasion(bert, "Berts Anlass", "2026-12-18", "ONCE");
        JsonNode before = getOccasion(bert, id);

        assertProblem(anna.put(occasionPath(id), OccasionBody.of("", "x", "y").toMap()), 404, "NOT_FOUND");
        assertProblem(
                anna.put(
                        occasionPath(id),
                        OccasionBody.of("Gekapert", "2026-12-18", "ONCE").toMap()),
                404,
                "NOT_FOUND");
        assertThat(getOccasion(bert, id)).isEqualTo(before);
    }

    @ParameterizedTest(name = "{0} fehlt")
    @ValueSource(strings = {"name", "date", "recurrence"})
    @DisplayName("Vertrag OccasionInput: fehlender Schlüssel beim Ändern → 400 REQUIRED, Anlass unverändert")
    void missingKey(String field) {
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode before = getOccasion(anna, id);

        assertFieldError(
                anna.put(
                        occasionPath(id),
                        OccasionBody.of("Neu", "2027-01-01", "YEARLY")
                                .without(field)
                                .toMap()),
                field,
                "REQUIRED");
        assertThat(getOccasion(anna, id)).isEqualTo(before);
    }

    @Test
    @DisplayName("Regel Backend: einmaligen Anlass in die Vergangenheit verlegen, obwohl Idee und"
            + " Geschenk (IN_PROGRESS) daran hängen → 200; nextDate und plannedDate null, Geschenk bleibt IN_PROGRESS")
    void moveOnceIntoPastWithGiftsAttached() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode idea = createIdea(anna, person, "Buch", id);
        JsonNode gift = inProgressGift(anna, person, "Schal", id);
        assertThat(idea.path("plannedDate").asString()).isEqualTo("2026-12-18");

        JsonNode occasion = ok(
                anna.put(
                        occasionPath(id),
                        OccasionBody.of("Wichteln", "2026-11-20", "ONCE").toMap()),
                "ändern");

        assertNullField(occasion, "nextDate");
        JsonNode ideaAfter = getGift(anna, id(idea));
        assertThat(ideaAfter.path("occasionId").asString()).isEqualTo(id);
        assertNullField(ideaAfter, "plannedDate");
        JsonNode giftAfter = getGift(anna, id(gift));
        assertThat(giftAfter.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(giftAfter.path("occasionId").asString()).isEqualTo(id);
        assertNullField(giftAfter, "plannedDate");
    }

    @Test
    @DisplayName("Vertrag Gift: Umbenennen und neues Datum wirken sofort auf occasionName und plannedDate der"
            + " Einträge (plannedDate nie gespeichert)")
    void renameShowsInGifts() {
        String person = personWithoutBirthday(anna, "Max");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode gift = inProgressGift(anna, person, "Schal", id);

        anna.put(
                occasionPath(id),
                OccasionBody.of("Julklapp", "2027-01-06", "YEARLY").toMap());

        JsonNode after = getGift(anna, id(gift));
        assertThat(after.path("occasionName").asString()).isEqualTo("Julklapp");
        assertThat(after.path("plannedDate").asString()).isEqualTo("2027-01-06");
    }
}
