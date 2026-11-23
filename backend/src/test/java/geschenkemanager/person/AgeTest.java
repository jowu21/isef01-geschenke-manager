// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import geschenkemanager.testsupport.TestClock;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/**
 * Personen: {@code age} im Schema {@code Person} – heutiges Alter, beim Abruf berechnet; {@code null} ohne
 * Geburtsjahr ({@code openapi.yaml}; Katalog Teil D: Geburtstag am 29.02. gilt in Jahren ohne Schaltjahr am 28.02.;
 * QZ-17 Jahreswechsel, 29.02., Zeitzone Europe/Vienna). „Heute“ kommt aus der {@link TestClock}, Standard 21.11.2026.
 */
@IntegrationTest
@DisplayName("Personen: Alter")
class AgeTest extends PersonApiTestBase {

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("Vertrag Person: Geburtstag ohne Jahr → age null (nextBirthday trotzdem gesetzt)")
    void withoutYearIsNull() {
        JsonNode person = get(createWithBirthday(3, 4, null));

        assertThat(person.has("age")).as("age vorhanden").isTrue();
        assertThat(person.path("age").isNull()).as("age null").isTrue();
        assertThat(person.path("nextBirthday").asString()).isEqualTo("2027-04-03");
    }

    @Test
    @DisplayName("Vertrag Person, Grenzwert: Geburtstag heute → neues Alter; Geburtstag morgen → noch das alte")
    void birthdayTodayAndTomorrow() {
        assertThat(ageOf(createWithBirthday(21, 11, 1990))).isEqualTo(36);
        assertThat(ageOf(createWithBirthday(22, 11, 1990))).isEqualTo(35);
    }

    @Test
    @DisplayName("Vertrag Person, Grenzwert: heute geboren → age 0")
    void bornTodayIsZero() {
        assertThat(ageOf(createWithBirthday(21, 11, 2026))).isZero();
    }

    @Test
    @DisplayName("QZ-17 Jahreswechsel: geboren am 01.01. – am 31.12. noch das alte Alter, am 01.01. das neue")
    void yearChange() {
        String id = createWithBirthday(1, 1, 2000);

        clock.setToday(LocalDate.of(2026, 12, 31));
        assertThat(ageOf(id)).isEqualTo(26);

        clock.setToday(LocalDate.of(2027, 1, 1));
        assertThat(ageOf(id)).isEqualTo(27);
    }

    @Test
    @DisplayName("Katalog Teil D, QZ-17: geboren 29.02. – im Jahr ohne Schaltjahr älter ab dem 28.02., im Schaltjahr"
            + " erst am 29.02.")
    void leapDayBirthday() {
        String id = createWithBirthday(29, 2, 2000);

        clock.setToday(LocalDate.of(2027, 2, 27));
        assertThat(ageOf(id)).as("27.02.2027").isEqualTo(26);
        clock.setToday(LocalDate.of(2027, 2, 28));
        assertThat(ageOf(id)).as("28.02.2027").isEqualTo(27);

        clock.setToday(LocalDate.of(2028, 2, 28));
        assertThat(ageOf(id)).as("28.02.2028").isEqualTo(27);
        clock.setToday(LocalDate.of(2028, 2, 29));
        assertThat(ageOf(id)).as("29.02.2028").isEqualTo(28);
    }

    @Test
    @DisplayName("QZ-17 Zeitzone: 20.11. 23:30 UTC ist in Wien schon der 21.11. → Geburtstag 21.11. zählt schon")
    void viennaDecidesToday() {
        String id = createWithBirthday(21, 11, 1990);

        clock.setInstant(Instant.parse("2026-11-20T23:30:00Z"));

        assertThat(ageOf(id)).isEqualTo(36);
    }

    // ---------------------------------------------------------------- Hilfen

    private String createWithBirthday(int day, int month, Integer year) {
        return createPerson(anna, PersonBody.create("Geburtstagskind", "Freund").birthday(day, month, year))
                .path("id")
                .asString();
    }

    private JsonNode get(String id) {
        return anna.get(PERSONS + "/" + id).json();
    }

    /** {@code age} aus {@code GET /persons/{id}}; schlägt fehl, wenn es keine Ganzzahl ist. */
    private int ageOf(String id) {
        JsonNode age = get(id).path("age");
        assertThat(age.isIntegralNumber()).as("age ist eine Ganzzahl: %s", age).isTrue();
        return age.asInt();
    }
}
