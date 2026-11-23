// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import geschenkemanager.testsupport.TestClock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/**
 * Anlässe: {@code GET /occasions} liefert die festen Anlässe Geburtstag und Weihnachten (E3.1) je Konto, mit den
 * zugewiesenen Personen (E3.3), in der Reihenfolge des Vertrags (Geburtstag, Weihnachten). „Heute“ kommt aus der
 * {@link TestClock}.
 */
@IntegrationTest
@DisplayName("Anlässe: feste Anlässe Geburtstag und Weihnachten")
class FixedOccasionsTest extends PersonApiTestBase {

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("E3.1, Vertrag listOccasions: genau Geburtstag und Weihnachten, in dieser Reihenfolge")
    void twoFixedOccasionsInOrder() {
        List<JsonNode> occasions = listOccasions(anna);

        assertThat(occasions).extracting(o -> o.path("kind").asString()).containsExactly("BIRTHDAY", "CHRISTMAS");
        assertThat(occasions).extracting(o -> o.path("name").asString()).containsExactly("Geburtstag", "Weihnachten");
    }

    @Test
    @DisplayName("E3.1, Vertrag Occasion: Geburtstag ohne date und nextDate (Datum je Person), jährlich")
    void birthdayOccasionFields() {
        JsonNode birthday = occasion(anna, "BIRTHDAY");

        assertThat(birthday.path("id").asString()).isNotBlank();
        assertThat(birthday.path("date").isNull()).as("date null").isTrue();
        assertThat(birthday.path("nextDate").isNull()).as("nextDate null").isTrue();
        assertThat(birthday.path("recurrence").asString()).isEqualTo("YEARLY");
        assertThat(birthday.path("personIds").isArray()).isTrue();
    }

    @Test
    @DisplayName("E3.1, QZ-17: am 24.12. ist nextDate heute; date null, jährlich")
    void christmasNextDateOnChristmasEve() {
        clock.setToday(LocalDate.of(2026, 12, 24));

        JsonNode christmas = occasion(anna, "CHRISTMAS");
        assertThat(christmas.path("nextDate").asString()).isEqualTo("2026-12-24");
        assertThat(christmas.has("date")).as("date vorhanden").isTrue();
        assertThat(christmas.path("date").isNull()).as("date null").isTrue();
        assertThat(christmas.path("recurrence").asString()).isEqualTo("YEARLY");
    }

    @Test
    @DisplayName("E3.1, QZ-17: am 25.12. ist nextDate der 24.12. des nächsten Jahres")
    void christmasNextDateAfterChristmas() {
        clock.setToday(LocalDate.of(2026, 12, 25));

        assertThat(occasion(anna, "CHRISTMAS").path("nextDate").asString()).isEqualTo("2027-12-24");
    }

    @Test
    @DisplayName("E3.1, QZ-17 Zeitzone: 24.12. 23:30 UTC ist in Wien schon der 25.12. → nextDate im nächsten Jahr")
    void christmasEveLateUtcIsAlreadyChristmasInVienna() {
        clock.setInstant(Instant.parse("2026-12-24T23:30:00Z"));

        assertThat(occasion(anna, "CHRISTMAS").path("nextDate").asString()).isEqualTo("2027-12-24");
    }

    @Test
    @DisplayName("E3.3: personIds zeigen die zugewiesenen Personen je Anlass")
    void personIdsShowAssignments() {
        String withBirthday = createPerson(
                        anna,
                        PersonBody.create("Anna Mit", "Freundin")
                                .birthday(3, 4, 1990)
                                .occasionIds(List.of(birthdayId(anna), christmasId(anna))))
                .path("id")
                .asString();
        String christmasOnly = createPerson(
                        anna, PersonBody.create("Christa Ohne", "Kollegin").occasionIds(List.of(christmasId(anna))))
                .path("id")
                .asString();

        assertThat(strings(occasion(anna, "BIRTHDAY").path("personIds"))).containsExactly(withBirthday);
        assertThat(strings(occasion(anna, "CHRISTMAS").path("personIds")))
                .containsExactlyInAnyOrder(withBirthday, christmasOnly);
    }

    @Test
    @DisplayName("QZ-08: jedes Konto hat eigene Anlässe (eigene IDs)")
    void occasionsArePerAccount() {
        assertThat(birthdayId(bert)).isNotEqualTo(birthdayId(anna));
        assertThat(christmasId(bert)).isNotEqualTo(christmasId(anna));
    }

    @Test
    @DisplayName("R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED")
    void withoutLogin() {
        assertProblem(new ApiClient(port).get(OCCASIONS), 401, "NOT_AUTHENTICATED");
    }
}
