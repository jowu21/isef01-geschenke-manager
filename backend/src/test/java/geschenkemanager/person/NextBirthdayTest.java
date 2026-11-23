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

/**
 * Personen: {@code nextBirthday} im Schema {@code Person} – nächster Geburtstag ab heute, beim Abruf berechnet
 * ({@code openapi.yaml}; Katalog Teil D: Geburtstag am 29.02. gilt in Jahren ohne Schaltjahr am 28.02.; QZ-17
 * Jahreswechsel, 29.02., Zeitzone Europe/Vienna). „Heute“ kommt aus der {@link TestClock}.
 */
@IntegrationTest
@DisplayName("Personen: nächster Geburtstag")
class NextBirthdayTest extends PersonApiTestBase {

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("Vertrag Person: ohne Geburtstag → nextBirthday null")
    void withoutBirthday() {
        assertThat(nextBirthdayOf(PersonBody.create("Ohne", "Freund"))).isNull();
    }

    @Test
    @DisplayName("Vertrag Person „ab heute“: Geburtstag heute → nextBirthday heute")
    void birthdayToday() {
        assertThat(nextBirthday(21, 11, 1990)).isEqualTo("2026-11-21");
    }

    @Test
    @DisplayName("Vertrag Person: Geburtstag gestern → im nächsten Jahr")
    void birthdayYesterday() {
        assertThat(nextBirthday(20, 11, 1990)).isEqualTo("2027-11-20");
    }

    @Test
    @DisplayName("QZ-17 Jahreswechsel: am 31.12. ist der nächste Geburtstag 01.01. im neuen Jahr")
    void yearChange() {
        clock.setToday(LocalDate.of(2026, 12, 31));

        assertThat(nextBirthday(1, 1, 1990)).isEqualTo("2027-01-01");
    }

    @Test
    @DisplayName("Katalog Teil D, QZ-17: 29.02. im Jahr ohne Schaltjahr → 28.02. (am 27.02. und am 28.02.)")
    void leapDayInCommonYear() {
        String id = createWithBirthday(29, 2, 2000);

        clock.setToday(LocalDate.of(2027, 2, 27));
        assertThat(nextBirthdayOf(id)).isEqualTo("2027-02-28");

        clock.setToday(LocalDate.of(2027, 2, 28));
        assertThat(nextBirthdayOf(id)).as("am 28.02. ist der Geburtstag heute").isEqualTo("2027-02-28");

        clock.setToday(LocalDate.of(2027, 3, 1));
        assertThat(nextBirthdayOf(id))
                .as("danach im nächsten (Schalt-)Jahr am 29.02.")
                .isEqualTo("2028-02-29");
    }

    @Test
    @DisplayName("QZ-17 Jahreswechsel: geboren am 31.12., heute 01.01. → 31.12. desselben Jahres")
    void dayAfterNewYear() {
        clock.setToday(LocalDate.of(2027, 1, 1));

        assertThat(nextBirthday(31, 12, 1990)).isEqualTo("2027-12-31");
    }

    @Test
    @DisplayName("Katalog Teil D, QZ-17: 29.02.-Geburtstag am 01.03. eines Schaltjahrs → 28.02. des Folgejahrs")
    void leapDayAfterLeapDayPassed() {
        String id = createWithBirthday(29, 2, 2000);

        clock.setToday(LocalDate.of(2028, 3, 1));

        assertThat(nextBirthdayOf(id)).isEqualTo("2029-02-28");
    }

    @Test
    @DisplayName("QZ-17: 29.02. im Schaltjahr → 29.02.")
    void leapDayInLeapYear() {
        String id = createWithBirthday(29, 2, 2000);

        clock.setToday(LocalDate.of(2028, 2, 28));

        assertThat(nextBirthdayOf(id)).isEqualTo("2028-02-29");
    }

    @Test
    @DisplayName("QZ-17: am 29.02. eines Schaltjahrs ist der Geburtstag 29.02. heute")
    void onLeapDayItself() {
        String id = createWithBirthday(29, 2, 2000);

        clock.setToday(LocalDate.of(2028, 2, 29));

        assertThat(nextBirthdayOf(id)).isEqualTo("2028-02-29");
    }

    @Test
    @DisplayName("QZ-17: 29.02. ohne Jahr am 21.11.2026 → 28.02.2027")
    void leapDayWithoutYear() {
        assertThat(nextBirthday(29, 2, null)).isEqualTo("2027-02-28");
    }

    @Test
    @DisplayName("QZ-17 Zeitzone: 20.11. 23:30 UTC ist in Wien schon der 21.11. → Geburtstag 21.11. ist heute")
    void viennaDecidesToday() {
        clock.setInstant(Instant.parse("2026-11-20T23:30:00Z"));

        assertThat(nextBirthday(21, 11, 1990)).isEqualTo("2026-11-21");
    }

    // ---------------------------------------------------------------- Hilfen

    private String nextBirthday(int day, int month, Integer year) {
        return nextBirthdayOf(createWithBirthday(day, month, year));
    }

    private String createWithBirthday(int day, int month, Integer year) {
        return createPerson(anna, PersonBody.create("Geburtstagskind", "Freund").birthday(day, month, year))
                .path("id")
                .asString();
    }

    private String nextBirthdayOf(PersonBody body) {
        return nextBirthdayOf(createPerson(anna, body).path("id").asString());
    }

    /** {@code nextBirthday} aus {@code GET /persons/{id}}, {@code null} wenn leer. */
    private String nextBirthdayOf(String id) {
        var value = anna.get(PERSONS + "/" + id).json().path("nextBirthday");
        return value.isNull() ? null : value.asString();
    }
}
