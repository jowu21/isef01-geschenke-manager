// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Anlässe: {@code PUT /occasions/{id}/persons} (E3.3, E3.4): ersetzt die Zuweisungen eines Anlasses in einem Schritt
 * (atomar). Person ohne Geburtstag beim Anlass Geburtstag → 409 {@code NO_BIRTHDAY}.
 */
@IntegrationTest
@DisplayName("Anlässe: Personen zuweisen")
class OccasionPersonsTest extends GiftApiTestBase {

    @Test
    @DisplayName("E3.3, E3.4: ersetzt die Zuweisungen; [] wählt alle ab; occasionIds der Personen folgen")
    void replacesAssignments() {
        String max = personWithoutBirthday(anna, "Max");
        String eva = personWithoutBirthday(anna, "Eva");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");

        JsonNode first = ok(setOccasionPersons(anna, id, List.of(max, eva)), "zuweisen");
        assertThat(strings(first.path("personIds"))).containsExactlyInAnyOrder(max, eva);
        assertThat(getOccasion(anna, id)).isEqualTo(first);

        JsonNode second = ok(setOccasionPersons(anna, id, List.of(eva)), "zuweisen");
        assertThat(strings(second.path("personIds"))).containsExactly(eva);
        assertThat(strings(anna.get(PERSONS + "/" + max).json().path("occasionIds")))
                .doesNotContain(id);
        assertThat(strings(anna.get(PERSONS + "/" + eva).json().path("occasionIds")))
                .containsExactly(id);

        assertEmptyList(ok(setOccasionPersons(anna, id, List.of()), "abwählen").path("personIds"));
    }

    @Test
    @DisplayName("E3.3: Weihnachten geht auch für Personen ohne Geburtstag")
    void christmasWithoutBirthday() {
        String max = personWithoutBirthday(anna, "Max");

        assertThat(strings(ok(setOccasionPersons(anna, christmasId(anna), List.of(max)), "zuweisen")
                        .path("personIds")))
                .containsExactly(max);
    }

    @Test
    @DisplayName("Vertrag setOccasionPersons NO_BIRTHDAY: eine Person ohne Geburtstag → 409, atomar: bisherige"
            + " Zuweisungen unverändert, auch die gültige Person nicht zugewiesen")
    void birthdayWithoutBirthdayIsAtomic() {
        String withBirthday = personWithBirthday(anna, "Max", 3, 4, 1990);
        String other = personWithBirthday(anna, "Eva", 5, 6, null);
        String without = personWithoutBirthday(anna, "Ohne");
        String birthday = birthdayId(anna);
        ok(setOccasionPersons(anna, birthday, List.of(withBirthday)), "zuweisen");

        assertProblem(setOccasionPersons(anna, birthday, List.of(other, without)), 409, "NO_BIRTHDAY");

        assertThat(strings(getOccasion(anna, birthday).path("personIds"))).containsExactly(withBirthday);
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: unbekannte Person und Person ohne Geburtstag zugleich → 400 vor 409")
    void validationBeforeNoBirthday() {
        String without = personWithoutBirthday(anna, "Ohne");

        assertFieldError(
                setOccasionPersons(
                        anna,
                        birthdayId(anna),
                        List.of(without, UUID.randomUUID().toString())),
                "personIds[1]",
                "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Person eines anderen Kontos → 400 an personIds[0]")
    void personOfOtherAccount() {
        String bertsPerson = personWithoutBirthday(bert, "Berts Max");
        String id = createOccasion(anna, "Wichteln", "2026-12-18", "ONCE");

        assertFieldError(setOccasionPersons(anna, id, List.of(bertsPerson)), "personIds[0]", "UNKNOWN_REFERENCE");
        assertEmptyList(getOccasion(anna, id).path("personIds"));
    }

    @Test
    @DisplayName("Vertrag uniqueItems, Regel Backend: dieselbe Person zweimal → 400 DUPLICATE an personIds[1]")
    void duplicatePerson() {
        String max = personWithoutBirthday(anna, "Max");

        assertFieldError(setOccasionPersons(anna, christmasId(anna), List.of(max, max)), "personIds[1]", "DUPLICATE");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED: null und keine UUID als Eintrag → 400 an personIds[n]")
    void malformedEntries() {
        assertFieldError(
                setOccasionPersons(anna, christmasId(anna), Arrays.asList((String) null)), "personIds[0]", "MALFORMED");
        assertFieldError(setOccasionPersons(anna, christmasId(anna), List.of("abc")), "personIds[0]", "MALFORMED");
    }

    @ParameterizedTest(name = "Body {0}")
    @ValueSource(strings = {"{}", "{\"personIds\": null}"})
    @DisplayName("Vertrag setOccasionPersons (personIds Pflicht): fehlt oder null → 400 REQUIRED")
    void personIdsRequired(String body) {
        assertFieldError(anna.put(occasionPath(christmasId(anna)) + "/persons", body), "personIds", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag setOccasionPersons NOT_FOUND: Anlass eines anderen Kontos oder unbekannt → 404, auch mit"
            + " ungültigem Body (404 vor 400)")
    void unknownOccasion() {
        String max = personWithoutBirthday(anna, "Max");

        assertProblem(setOccasionPersons(anna, christmasId(bert), List.of(max)), 404, "NOT_FOUND");
        assertProblem(anna.put(occasionPath(UUID.randomUUID().toString()) + "/persons", "{}"), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: ohne Token → 403, Zuweisungen unverändert")
    void withoutCsrfToken() {
        String max = personWithoutBirthday(anna, "Max");
        anna.useNoCsrfToken();

        ApiResponse response = setOccasionPersons(anna, christmasId(anna), List.of(max));

        assertProblem(response, 403, "CSRF_INVALID");
        anna.useCsrfCookie();
        assertEmptyList(occasion(anna, "CHRISTMAS").path("personIds"));
    }
}
