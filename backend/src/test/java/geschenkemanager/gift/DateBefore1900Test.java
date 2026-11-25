// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Datumsfelder {@code date} (Anlass) und {@code givenDate} (Eintrag) mit einem Jahr vor 1900 (Regel Backend, wie
 * {@code birthday.year} mit {@code minimum: 1900} im Vertrag): 400 {@code OUT_OF_RANGE} am Feld; der 01.01.1900 ist
 * erlaubt.
 */
@IntegrationTest
@DisplayName("Datumsfelder: Jahr vor 1900")
class DateBefore1900Test extends GiftApiTestBase {

    private static final String FIRST_ALLOWED = "1900-01-01";

    // ---------------------------------------------------------------- Anlass

    @ParameterizedTest(name = "date {0}")
    @ValueSource(strings = {"1899-12-31", "0000-01-01"})
    @DisplayName("Regel Backend: POST /occasions mit Jahr vor 1900 → 400 OUT_OF_RANGE an date; 01.01.1900 erlaubt")
    void createOccasion(String date) {
        assertFieldError(
                anna.post(OCCASIONS, OccasionBody.of("Alt", date, "ONCE").toMap()), "date", "OUT_OF_RANGE");
        assertThat(customOccasions(anna)).isEmpty();

        JsonNode occasion = createOccasion(anna, OccasionBody.of("Alt", FIRST_ALLOWED, "YEARLY"));
        assertThat(occasion.path("date").asString()).isEqualTo(FIRST_ALLOWED);
        assertThat(occasion.path("nextDate").asString()).isEqualTo("2027-01-01");
    }

    @ParameterizedTest(name = "date {0}")
    @ValueSource(strings = {"1899-12-31", "0000-01-01"})
    @DisplayName("Regel Backend: PUT /occasions/{id} mit Jahr vor 1900 → 400 OUT_OF_RANGE an date, unverändert;"
            + " 01.01.1900 erlaubt")
    void updateOccasion(String date) {
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");
        JsonNode before = getOccasion(anna, id);

        assertFieldError(
                anna.put(
                        occasionPath(id),
                        OccasionBody.of("Wichteln", date, "ONCE").toMap()),
                "date",
                "OUT_OF_RANGE");
        assertThat(getOccasion(anna, id)).isEqualTo(before);

        JsonNode after = ok(
                anna.put(
                        occasionPath(id),
                        OccasionBody.of("Wichteln", FIRST_ALLOWED, "ONCE").toMap()),
                "ändern");
        assertThat(after.path("date").asString()).isEqualTo(FIRST_ALLOWED);
    }

    // ---------------------------------------------------------------- Eintrag

    @ParameterizedTest(name = "givenDate {0}")
    @ValueSource(strings = {"1899-12-31", "0000-01-01"})
    @DisplayName("Regel Backend: POST /gifts mit givenDate vor 1900 → 400 OUT_OF_RANGE an givenDate; 01.01.1900"
            + " erlaubt")
    void createGift(String givenDate) {
        String person = personWithoutBirthday(anna, "Max");

        assertFieldError(
                anna.post(
                        GIFTS,
                        GiftBody.create(person, "Uhr").givenDate(givenDate).toMap()),
                "givenDate",
                "OUT_OF_RANGE");
        assertThat(listGifts(anna)).isEmpty();

        assertThat(givenGift(anna, person, "Uhr", FIRST_ALLOWED)
                        .path("givenDate")
                        .asString())
                .isEqualTo(FIRST_ALLOWED);
    }

    @ParameterizedTest(name = "givenDate {0}")
    @ValueSource(strings = {"1899-12-31", "0000-01-01"})
    @DisplayName("Regel Backend: PUT /gifts an GIVEN mit givenDate vor 1900 → 400 OUT_OF_RANGE, unverändert;"
            + " 01.01.1900 erlaubt")
    void updateGift(String givenDate) {
        JsonNode given = givenGift(anna, personWithoutBirthday(anna, "Max"), "Uhr", "2026-01-01");

        assertFieldError(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given).givenDate(givenDate).toMap()),
                "givenDate",
                "OUT_OF_RANGE");
        assertThat(getGift(anna, id(given))).isEqualTo(given);

        JsonNode after = ok(
                anna.put(
                        giftPath(id(given)),
                        GiftBody.updateOf(given).givenDate(FIRST_ALLOWED).toMap()),
                "ändern");
        assertThat(after.path("givenDate").asString()).isEqualTo(FIRST_ALLOWED);
    }

    @ParameterizedTest(name = "givenDate {0}")
    @ValueSource(strings = {"1899-12-31", "0000-01-01"})
    @DisplayName("Regel Backend: give mit givenDate vor 1900 → 400 OUT_OF_RANGE, Status unverändert; 01.01.1900"
            + " erlaubt")
    void giveGift(String givenDate) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Uhr");

        assertFieldError(give(anna, id(idea), givenDate), "givenDate", "OUT_OF_RANGE");
        assertThat(getGift(anna, id(idea))).isEqualTo(idea);

        ApiResponse response = give(anna, id(idea), FIRST_ALLOWED);
        assertThat(ok(response, "verschenken").path("givenDate").asString()).isEqualTo(FIRST_ALLOWED);
    }
}
