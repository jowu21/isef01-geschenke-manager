// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.NotificationApiTestBase;
import geschenkemanager.testsupport.PersonBody;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Benachrichtigungen zum Geburtstag (E6.2, QZ-17; Vertrag listNotifications): für jede dem Geburtstag zugewiesene
 * Person, sobald der nächste Geburtstag höchstens 30 Tage entfernt ist; sichtbar bis einschließlich zum Geburtstag.
 * „Heute“ nach Europe/Vienna. Ungültig gewordene Meldungen (Person abgewählt, Geburtstag geändert oder entfernt)
 * löscht der nächste Lauf (Regel Backend).
 */
@IntegrationTest
@DisplayName("Benachrichtigungen: Geburtstag")
class BirthdayNotificationTest extends NotificationApiTestBase {

    @ParameterizedTest(name = "{0}: Geburtstag {1}.{2}. in 30 Tagen, {3}.{4}. in 31 Tagen")
    @CsvSource({
        "2026-11-21, 21, 12, 22, 12, 2026-12-21",
        "2026-12-15, 14, 1, 15, 1, 2027-01-14",
        "2027-02-01, 3, 3, 4, 3, 2027-03-03"
    })
    @DisplayName("E6.2, QZ-17: Geburtstag in 30 Tagen → Meldung, in 31 Tagen nicht, am nächsten Tag schon (Monat mit"
            + " 30 Tagen, Jahreswechsel, Februar); nicht zugewiesene Person nie")
    void windowIsThirtyDays(String today, int day30, int month30, int day31, int month31, String expectedDate) {
        clock.setToday(LocalDate.parse(today));
        String max = birthdayPerson(anna, "Max", day30, month30, 1990);
        String eva = birthdayPerson(anna, "Eva", day31, month31, 1990);
        personWithBirthday(anna, "Otto ohne Zuweisung", day30, month30, 1990);

        JsonNode notification = onlyNotification(anna);

        assertThat(notification.path("type").asString()).isEqualTo("BIRTHDAY");
        assertThat(notification.path("issuedOn").asString()).isEqualTo(today);
        assertThat(notification.path("occasionDate").asString()).isEqualTo(expectedDate);
        assertThat(notification.path("occasionName").asString())
                .isEqualTo(occasion(anna, "BIRTHDAY").path("name").asString());
        assertThat(notification.path("read").asBoolean()).isFalse();
        assertThat(entryPersonIds(notification)).containsExactly(max);
        JsonNode entry = entryOf(notification, max);
        assertThat(entry.path("personName").asString()).isEqualTo("Max");
        assertThat(entry.path("bestState").asString()).isEqualTo("NONE");
        assertEmptyList(entry.path("gifts"));

        clock.setToday(LocalDate.parse(today).plusDays(1));

        assertThat(notifications(anna))
                .extracting(n -> entryPersonIds(n).getFirst())
                .containsExactly(max, eva);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "Winterzeit: 21.11. 23:30 UTC = 22.11. 00:30 Wien, 2026-11-21T23:30:00Z, 22, 12, 2026-11-22, 2026-12-22",
        "Sommerzeit: 30.06. 22:30 UTC = 01.07. 00:30 Wien, 2027-06-30T22:30:00Z, 31, 7, 2027-07-01, 2027-07-31"
    })
    @DisplayName("QZ-17: „heute“ nach Wiener Zeit, nicht UTC: kurz nach Mitternacht in Wien ist der Geburtstag in 30"
            + " Tagen schon fällig (nach UTC wären es 31)")
    void viennaNotUtc(String label, String instant, int day, int month, String issuedOn, String occasionDate) {
        clock.setInstant(Instant.parse(instant));
        birthdayPerson(anna, "Max", day, month, 1990);

        JsonNode notification = onlyNotification(anna);

        assertThat(notification.path("issuedOn").asString()).isEqualTo(issuedOn);
        assertThat(notification.path("occasionDate").asString()).isEqualTo(occasionDate);
    }

    @Test
    @DisplayName("Vertrag listNotifications: sichtbar bis einschließlich zum Geburtstag (23:59 Wien), ab 00:00 des"
            + " Folgetags nicht mehr; Person mit Geburtstag gestern bekommt keine Meldung")
    void visibleUntilBirthdayInclusive() {
        birthdayPerson(anna, "Max", 25, 11, 1990);
        assertThat(onlyNotification(anna).path("occasionDate").asString()).isEqualTo("2026-11-25");

        clock.set(LocalDateTime.of(2026, 11, 25, 23, 59));
        assertThat(onlyNotification(anna).path("occasionDate").asString()).isEqualTo("2026-11-25");

        clock.set(LocalDateTime.of(2026, 11, 26, 0, 0));
        assertThat(notifications(anna)).isEmpty();

        birthdayPerson(anna, "Eva", 25, 11, 1990);
        assertThat(notifications(anna)).isEmpty();
    }

    @Test
    @DisplayName("QZ-17, Regel Backend 29.02.: Geburtstag 29.02. gilt 2027 am 28.02. (Meldung ab 29.01.2027), im"
            + " Schaltjahr 2028 am 29.02. (Meldung ab 30.01.2028, am 29.01.2028 noch nicht)")
    void leapDayBirthday() {
        birthdayPerson(anna, "Max", 29, 2, 2000);

        clock.setToday(LocalDate.of(2027, 1, 28));
        assertThat(notifications(anna)).isEmpty();

        clock.setToday(LocalDate.of(2027, 1, 29));
        assertThat(onlyNotification(anna).path("occasionDate").asString()).isEqualTo("2027-02-28");

        clock.setToday(LocalDate.of(2028, 1, 29));
        assertThat(notifications(anna)).isEmpty();

        clock.setToday(LocalDate.of(2028, 1, 30));
        assertThat(onlyNotification(anna).path("occasionDate").asString()).isEqualTo("2028-02-29");
    }

    @Test
    @DisplayName("Vertrag listNotifications, Regel Backend: Person vom Geburtstag abgewählt → Meldung gelöscht (nicht"
            + " nur ausgeblendet); wieder zugewiesen → neue, ungelesene Meldung")
    void unassignDeletesNotification() {
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);
        JsonNode first = onlyNotification(anna);
        assertThat(markRead(anna, id(first)).status()).isEqualTo(204);

        updatePerson(max, maxBody(10, 12, false));

        assertThat(notifications(anna)).isEmpty();
        assertThat(rowsMentioning("notification", id(first)))
                .as("gespeicherte Meldung")
                .isZero();

        updatePerson(max, maxBody(10, 12, true));

        JsonNode again = onlyNotification(anna);
        assertThat(id(again)).isNotEqualTo(id(first));
        assertThat(again.path("read").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("Vertrag listNotifications, Regel Backend: Geburtstag geändert → alte Meldung gelöscht, neue für das"
            + " neue Datum, ungelesen; Geburtstag entfernt → keine Meldung, nichts mehr gespeichert")
    void birthdayChangedOrRemoved() {
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);
        JsonNode old = onlyNotification(anna);
        markRead(anna, id(old));

        updatePerson(max, maxBody(12, 12, true));

        JsonNode changed = onlyNotification(anna);
        assertThat(changed.path("occasionDate").asString()).isEqualTo("2026-12-12");
        assertThat(changed.path("read").asBoolean()).isFalse();
        assertThat(id(changed)).isNotEqualTo(id(old));
        assertThat(rowsMentioning("notification", id(old))).as("alte Meldung").isZero();

        updatePerson(max, PersonBody.update("Max", "Freund"));

        assertThat(notifications(anna)).isEmpty();
        assertThat(rowsMentioning("notification", max))
                .as("Meldungen der Person")
                .isZero();
    }

    @Test
    @DisplayName("Vertrag deletePerson: Person löschen löscht ihre Meldungen")
    void deletePersonDeletesNotifications() {
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);
        onlyNotification(anna);

        assertThat(anna.delete(PERSONS + "/" + max).status()).isEqualTo(204);

        assertThat(notifications(anna)).isEmpty();
        assertThat(rowsMentioning("notification", max)).isZero();
    }

    /** Body für PUT der Person Max mit Geburtstag (Jahr 1990), dem Geburtstag zugewiesen oder nicht. */
    private PersonBody maxBody(int day, int month, boolean assigned) {
        return PersonBody.update("Max", "Freund")
                .birthday(day, month, 1990)
                .occasionIds(assigned ? List.of(birthdayId(anna)) : List.of());
    }

    private void updatePerson(String personId, PersonBody body) {
        ok(anna.put(PERSONS + "/" + personId, body.toMap()), "Person ändern");
    }
}
