// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonBody;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Personen und ihre Einträge: {@code PUT /persons/{id}} (Vertrag updatePerson: Geburtstag entfernen bei Geschenken
 * für den Geburtstag → 409 {@code BIRTHDAY_IN_USE}; Ideen für den Geburtstag verlieren „geplant für“, Invariante I1)
 * und {@code DELETE /persons/{id}} (E1.2: alle Einträge jedes Status samt Aufgaben; QZ-06).
 */
@IntegrationTest
@DisplayName("Personen: Regeln mit Einträgen")
class PersonGiftRulesTest extends GiftApiTestBase {

    // ---------------------------------------------------------------- PUT /persons

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"IN_PROGRESS", "READY"})
    @DisplayName("Vertrag updatePerson BIRTHDAY_IN_USE: Geburtstag entfernen, während ein Geschenk für den"
            + " Geburtstag geplant ist → 409; Person und Geschenk unverändert")
    void removeBirthdayInUse(String status) {
        String person = personWithBirthday(anna, "Max", 3, 4, 1990);
        JsonNode gift = status.equals("READY")
                ? readyGift(anna, person, "Buch", birthdayId(anna))
                : inProgressGift(anna, person, "Buch", birthdayId(anna));
        JsonNode before = anna.get(PERSONS + "/" + person).json();

        assertProblem(
                anna.put(
                        PERSONS + "/" + person,
                        PersonBody.update("Max", "Freund").toMap()),
                409,
                "BIRTHDAY_IN_USE");

        assertThat(anna.get(PERSONS + "/" + person).json()).isEqualTo(before);
        assertThat(getGift(anna, id(gift))).isEqualTo(gift);
    }

    @Test
    @DisplayName("Regel Backend Prüfreihenfolge: Name leer und Geburtstag in Verwendung → 400 vor 409")
    void validationBeforeBirthdayInUse() {
        String person = personWithBirthday(anna, "Max", 3, 4, 1990);
        inProgressGift(anna, person, "Buch", birthdayId(anna));

        assertFieldError(
                anna.put(PERSONS + "/" + person, PersonBody.update("", "Freund").toMap()), "name", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag updatePerson, I1: Geburtstag entfernen → Ideen für den Geburtstag verlieren „geplant für“;"
            + " Ideen für Weihnachten bleiben")
    void removeBirthdayClearsPlannedIdeas() {
        String person = personWithBirthday(anna, "Max", 3, 4, 1990);
        JsonNode forBirthday = createIdea(anna, person, "Buch", birthdayId(anna));
        JsonNode forChristmas = createIdea(anna, person, "Socken", christmasId(anna));

        assertThat(anna.put(
                                PERSONS + "/" + person,
                                PersonBody.update("Max", "Freund").toMap())
                        .status())
                .isEqualTo(200);

        JsonNode after = getGift(anna, id(forBirthday));
        assertThat(after.path("status").asString()).isEqualTo("IDEA");
        assertNullField(after, "occasionId");
        assertNullField(after, "plannedDate");
        assertThat(after.path("tasks")).isEqualTo(forBirthday.path("tasks"));
        assertThat(getGift(anna, id(forChristmas))).isEqualTo(forChristmas);
    }

    @Test
    @DisplayName("Vertrag updatePerson: Geburtstag nur ändern (nicht entfernen) bei Geschenk für den Geburtstag → 200,"
            + " plannedDate folgt dem neuen Datum")
    void changeBirthdayWhileInUse() {
        String person = personWithBirthday(anna, "Max", 3, 4, 1990);
        JsonNode gift = inProgressGift(anna, person, "Buch", birthdayId(anna));

        assertThat(anna.put(
                                PERSONS + "/" + person,
                                PersonBody.update("Max", "Freund")
                                        .birthday(10, 12, null)
                                        .toMap())
                        .status())
                .isEqualTo(200);

        assertThat(getGift(anna, id(gift)).path("plannedDate").asString()).isEqualTo("2026-12-10");
    }

    @Test
    @DisplayName("Vertrag updatePerson: vergangenes Geschenk zum Geburtstag hindert das Entfernen nicht → 200,"
            + " Eintrag bleibt GIVEN mit occasionId und occasionName (Regel Backend: GIVEN braucht kein Geburtsdatum)")
    void givenDoesNotBlock() {
        String person = personWithBirthday(anna, "Max", 3, 4, 1990);
        JsonNode given = createGift(
                anna,
                GiftBody.create(person, "Tasse").occasionId(birthdayId(anna)).givenDate("2026-04-03"));

        assertThat(anna.put(
                                PERSONS + "/" + person,
                                PersonBody.update("Max", "Freund").toMap())
                        .status())
                .isEqualTo(200);

        JsonNode after = getGift(anna, id(given));
        assertThat(after.path("status").asString()).isEqualTo("GIVEN");
        assertThat(after.path("occasionId").asString()).isEqualTo(birthdayId(anna));
        assertThat(after.path("occasionName").asString()).isEqualTo("Geburtstag");
        assertThat(after.path("givenDate").asString()).isEqualTo("2026-04-03");
    }

    // ---------------------------------------------------------------- DELETE /persons

    @Test
    @DisplayName("E1.2, QZ-06: Person löschen löscht Einträge jedes Status samt Aufgaben; andere Personen und bert"
            + " unberührt")
    void deleteCascadesToGiftsAndTasks() {
        String person = personWithBirthday(anna, "Max", 3, 4, 1990);
        String other = personWithoutBirthday(anna, "Eva");
        List<JsonNode> gifts = List.of(
                createIdea(anna, person, "Idee", birthdayId(anna)),
                inProgressGift(anna, person, "In Arbeit", christmasId(anna)),
                readyGift(anna, person, "Fertig", birthdayId(anna)),
                givenGift(anna, person, "Vergangen", "2026-01-01"));
        JsonNode othersGift = createIdea(anna, other, "Evas Idee");
        JsonNode bertsGift = giftInStatus(bert, "IN_PROGRESS");

        assertThat(anna.delete(PERSONS + "/" + person).status()).isEqualTo(204);

        for (JsonNode gift : gifts) {
            assertProblem(anna.get(giftPath(id(gift))), 404, "NOT_FOUND");
            assertThat(countRows("task", "gift_id", id(gift)))
                    .as("Aufgaben von %s", id(gift))
                    .isZero();
        }
        assertThat(countRows("gift", "person_id", person)).isZero();
        assertThat(listGifts(anna)).extracting(g -> id(g)).containsExactly(id(othersGift));
        assertThat(getGift(bert, id(bertsGift))).isEqualTo(bertsGift);
    }

    @Test
    @DisplayName("Regel Backend: nach dem Löschen ist die Person als Filter unbekannt → GET /gifts?personId 400")
    void filterByDeletedPerson() {
        String person = personWithoutBirthday(anna, "Max");
        createIdea(anna, person, "Idee");

        anna.delete(PERSONS + "/" + person);

        assertFieldError(anna.get(GIFTS + "?personId=" + person), "personId", "UNKNOWN_REFERENCE");
    }
}
