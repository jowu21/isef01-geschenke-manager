// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Einträge lesen: {@code GET /gifts/{id}} und {@code GET /gifts[?personId]} (E5.1: Ideen, Geschenke und vergangene
 * Geschenke einer Person zugleich sichtbar). Sortierung laut Vertrag: nach {@code plannedDate} (ohne Datum zuletzt),
 * vergangene nach {@code givenDate} absteigend, sonst nach Titel. {@code plannedDate} wird bei jedem Abruf aus der
 * Uhr berechnet und nie gespeichert.
 */
@IntegrationTest
@DisplayName("Einträge: lesen und Liste")
class ReadGiftsTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- einzeln

    @Test
    @DisplayName("Vertrag getGift NOT_FOUND: unbekannte ID, keine UUID, Eintrag eines anderen Kontos → 404")
    void getNotFound() {
        JsonNode bertsGift = createIdea(bert, personWithoutBirthday(bert, "Berts Max"), "Buch");

        assertProblem(anna.get(giftPath(UUID.randomUUID().toString())), 404, "NOT_FOUND");
        assertProblem(anna.get(giftPath("keine-uuid")), 404, "NOT_FOUND");
        assertProblem(anna.get(giftPath(id(bertsGift))), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("R.4: ohne Anmeldung → 401 für Liste und Eintrag")
    void withoutLogin() {
        JsonNode gift = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        ApiClient guest = new ApiClient(port);

        assertProblem(guest.get(GIFTS), 401, "NOT_AUTHENTICATED");
        assertProblem(guest.get(giftPath(id(gift))), 401, "NOT_AUTHENTICATED");
    }

    // ---------------------------------------------------------------- plannedDate aus der Uhr

    @Test
    @DisplayName("QZ-17, Vertrag Gift plannedDate: Weihnachten am 24.12. heute, am 25.12. im nächsten Jahr")
    void plannedDateChristmasFollowsClock() {
        JsonNode gift = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch", christmasId(anna));

        clock.setToday(LocalDate.of(2026, 12, 24));
        assertThat(getGift(anna, id(gift)).path("plannedDate").asString()).isEqualTo("2026-12-24");

        clock.setToday(LocalDate.of(2026, 12, 25));
        assertThat(getGift(anna, id(gift)).path("plannedDate").asString()).isEqualTo("2027-12-24");
    }

    @Test
    @DisplayName("QZ-17, Regel Backend 29.02.: Geburtstag 29.02. → 28.02.2027, ab 01.03.2027 der 29.02.2028;"
            + " eigener Anlass jährlich am 29.02. ebenso")
    void plannedDateLeapDay() {
        String person = personWithBirthday(anna, "Max", 29, 2, 2000);
        String leap = createOccasion(anna, "Schalttag", "2024-02-29", "YEARLY");
        JsonNode forBirthday = createIdea(anna, person, "Buch", birthdayId(anna));
        JsonNode forCustom = createIdea(anna, person, "Kuchen", leap);

        assertThat(getGift(anna, id(forBirthday)).path("plannedDate").asString())
                .isEqualTo("2027-02-28");
        assertThat(getGift(anna, id(forCustom)).path("plannedDate").asString()).isEqualTo("2027-02-28");

        clock.setToday(LocalDate.of(2027, 3, 1));
        assertThat(getGift(anna, id(forBirthday)).path("plannedDate").asString())
                .isEqualTo("2028-02-29");
        assertThat(getGift(anna, id(forCustom)).path("plannedDate").asString()).isEqualTo("2028-02-29");
    }

    @Test
    @DisplayName("Vertrag Gift plannedDate: einmaliger Anlass heute → heute; ab morgen null (Eintrag bleibt"
            + " IN_PROGRESS mit Anlass)")
    void plannedDateOnceTodayAndAfter() {
        String once = createOccasion(anna, "Feier", "2026-11-21", "ONCE");
        JsonNode gift = inProgressGift(anna, personWithoutBirthday(anna, "Max"), "Buch", once);
        assertThat(gift.path("plannedDate").asString()).isEqualTo("2026-11-21");

        clock.setToday(LocalDate.of(2026, 11, 22));

        JsonNode after = getGift(anna, id(gift));
        assertNullField(after, "plannedDate");
        assertThat(after.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(after.path("occasionId").asString()).isEqualTo(once);
    }

    // ---------------------------------------------------------------- Liste

    @Test
    @DisplayName("Vertrag listGifts: offene Einträge nach plannedDate aufsteigend, gleiches Datum nach Titel, ohne"
            + " Datum zuletzt (untereinander nach Titel)")
    void sortOpenEntries() {
        String person = personWithBirthday(anna, "Max", 1, 12, 1990);
        String christmas = christmasId(anna);
        createIdea(anna, person, "Zeta ohne Datum");
        createIdea(anna, person, "Weihnachten B", christmas);
        inProgressGift(anna, person, "Geburtstag", birthdayId(anna));
        createIdea(anna, person, "Alpha ohne Datum");
        inProgressGift(anna, person, "Weihnachten A", christmas);

        assertThat(titles(listGifts(anna)))
                .containsExactly("Geburtstag", "Weihnachten A", "Weihnachten B", "Alpha ohne Datum", "Zeta ohne Datum");
    }

    @Test
    @DisplayName("Vertrag listGifts: vergangene Geschenke nach givenDate absteigend, gleiches Datum nach Titel")
    void sortGivenEntries() {
        String person = personWithoutBirthday(anna, "Max");
        givenGift(anna, person, "Alt", "2020-05-01");
        givenGift(anna, person, "Neu B", "2026-11-21");
        givenGift(anna, person, "Mittel", "2024-12-24");
        givenGift(anna, person, "Neu A", "2026-11-21");

        assertThat(titles(listGifts(anna))).containsExactly("Neu A", "Neu B", "Mittel", "Alt");
    }

    @Test
    @DisplayName("Regel Backend Sortierung gemischt: offene mit plannedDate, dann offene ohne Datum, dann vergangene"
            + " nach givenDate absteigend (Titel trennt nicht die Gruppen)")
    void sortMixedList() {
        String person = personWithoutBirthday(anna, "Max");
        givenGift(anna, person, "A vergangen alt", "2025-01-01");
        createIdea(anna, person, "Z ohne Datum");
        givenGift(anna, person, "A vergangen neu", "2026-11-20");
        createIdea(anna, person, "Z Weihnachten", christmasId(anna));
        createIdea(anna, person, "B ohne Datum");
        inProgressGift(anna, person, "Y Weihnachten", christmasId(anna));

        assertThat(titles(listGifts(anna)))
                .containsExactly(
                        "Y Weihnachten",
                        "Z Weihnachten",
                        "B ohne Datum",
                        "Z ohne Datum",
                        "A vergangen neu",
                        "A vergangen alt");
    }

    @Test
    @DisplayName("E5.1: ?personId liefert alle Einträge jedes Status nur dieser Person; ohne Filter alle des Kontos")
    void filterByPerson() {
        String max = personWithoutBirthday(anna, "Max");
        String eva = personWithoutBirthday(anna, "Eva");
        JsonNode idea = createIdea(anna, max, "Idee");
        JsonNode inProgress = inProgressGift(anna, max, "Geschenk", christmasId(anna));
        JsonNode given = givenGift(anna, max, "Vergangen", "2026-01-01");
        JsonNode evas = createIdea(anna, eva, "Evas Idee");
        createIdea(bert, personWithoutBirthday(bert, "Berts Max"), "Berts Idee");

        assertThat(listGifts(anna, max))
                .extracting(g -> id(g))
                .containsExactlyInAnyOrder(id(idea), id(inProgress), id(given));
        assertThat(listGifts(anna, eva)).extracting(g -> id(g)).containsExactly(id(evas));
        assertThat(listGifts(anna)).hasSize(4);
        listGifts(anna).forEach(GiftApiTestBase::assertGiftSchema);
    }

    @Test
    @DisplayName("Vertrag listGifts: Person ohne Einträge → items []")
    void personWithoutEntries() {
        String max = personWithoutBirthday(anna, "Max");

        assertThat(listGifts(anna, max)).isEmpty();
        assertEmptyList(anna.get(GIFTS + "?personId=" + max).json().path("items"));
    }

    @Test
    @DisplayName("QZ-08, Regel Backend: ?personId unbekannt oder Person eines anderen Kontos → 400 UNKNOWN_REFERENCE"
            + " an personId")
    void unknownPersonFilter() {
        String bertsPerson = personWithoutBirthday(bert, "Berts Max");
        createIdea(bert, bertsPerson, "Berts Idee");

        assertFieldError(anna.get(GIFTS + "?personId=" + UUID.randomUUID()), "personId", "UNKNOWN_REFERENCE");
        assertFieldError(anna.get(GIFTS + "?personId=" + bertsPerson), "personId", "UNKNOWN_REFERENCE");
    }

    @Test
    @DisplayName("Vertrag listGifts personId (format uuid): keine UUID → 400 MALFORMED an personId")
    void malformedPersonFilter() {
        assertFieldError(anna.get(GIFTS + "?personId=abc"), "personId", "MALFORMED");
    }
}
