// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.NotificationApiTestBase;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Benachrichtigungen zu Weihnachten (E7.1, QZ-17; Vertrag listNotifications): am 1., 8., 15. und 22.12., vor dem 1.12.
 * nie. Beim Nachholen entsteht nur die letzte fällige Meldung, {@code issuedOn} ist der Stichtag (Regel Backend). Je
 * Termin ist nur die neueste sichtbar; eine neue ersetzt die der Vorwoche und ist wieder ungelesen (BK-8). Ohne
 * zugewiesene Person keine Meldung (Regel Backend).
 */
@IntegrationTest
@DisplayName("Benachrichtigungen: Weihnachten")
class ChristmasNotificationTest extends NotificationApiTestBase {

    @Test
    @DisplayName("E7.1, QZ-17: 30.11. 23:59:59 Wien → keine Meldung; 01.12. 00:00 Wien (30.11. 23:00 UTC) → Meldung"
            + " CHRISTMAS_WEEKLY vom 01.12. für den 24.12., ungelesen, je zugewiesener Person eine Zeile")
    void startsOnFirstDecemberVienna() {
        String paula = christmasPerson(anna, "Paula");
        String rudi = christmasPerson(anna, "Rudi");
        personWithoutBirthday(anna, "Otto ohne Zuweisung");
        assertThat(notifications(anna)).isEmpty();

        clock.set(LocalDateTime.of(2026, 11, 30, 23, 59, 59));
        assertThat(notifications(anna)).isEmpty();

        clock.setInstant(Instant.parse("2026-11-30T23:00:00Z"));
        JsonNode notification = onlyNotification(anna);

        assertThat(notification.path("type").asString()).isEqualTo("CHRISTMAS_WEEKLY");
        assertThat(notification.path("issuedOn").asString()).isEqualTo("2026-12-01");
        assertThat(notification.path("occasionDate").asString()).isEqualTo("2026-12-24");
        assertThat(notification.path("occasionName").asString())
                .isEqualTo(occasion(anna, "CHRISTMAS").path("name").asString());
        assertThat(notification.path("read").asBoolean()).isFalse();
        assertThat(entryPersonIds(notification)).containsExactlyInAnyOrder(paula, rudi);
        assertThat(entryOf(notification, paula).path("personName").asString()).isEqualTo("Paula");
    }

    @Test
    @DisplayName("E7.1, BK-8: gelesene Meldung vom 01.12. bleibt bis 07.12.; am 08.12. ersetzt eine neue sie (neue ID,"
            + " ungelesen, Zähler 1); die alte ist nicht mehr sichtbar → read 404")
    void weeklyReplacesAndIsUnreadAgain() {
        christmasPerson(anna, "Paula");
        clock.setToday(LocalDate.of(2026, 12, 1));
        JsonNode first = onlyNotification(anna);
        assertThat(markRead(anna, id(first)).status()).isEqualTo(204);
        assertThat(unreadCount(anna)).isZero();

        clock.setToday(LocalDate.of(2026, 12, 7));
        JsonNode sameWeek = onlyNotification(anna);
        assertThat(id(sameWeek)).isEqualTo(id(first));
        assertThat(sameWeek.path("read").asBoolean()).isTrue();

        clock.setToday(LocalDate.of(2026, 12, 8));
        JsonNode second = onlyNotification(anna);

        assertThat(id(second)).isNotEqualTo(id(first));
        assertThat(second.path("issuedOn").asString()).isEqualTo("2026-12-08");
        assertThat(second.path("read").asBoolean()).isFalse();
        assertThat(unreadCount(anna)).isEqualTo(1);
        assertProblem(markRead(anna, id(first)), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Vertrag listNotifications Nachholregel: erster Abruf am 10.12. → nur die Meldung vom 08.12."
            + " (issuedOn = Stichtag), die vom 01.12. entsteht gar nicht; nach Pause bis 22.12. die vom 22.12.")
    void catchUpCreatesOnlyLatest() {
        christmasPerson(anna, "Paula");

        clock.setToday(LocalDate.of(2026, 12, 10));
        JsonNode caughtUp = onlyNotification(anna);

        assertThat(caughtUp.path("issuedOn").asString()).isEqualTo("2026-12-08");
        assertThat(storedNotifications()).as("gespeichert: nur die vom 08.12.").isEqualTo(1);

        markRead(anna, id(caughtUp));
        long before = storedNotifications();
        clock.setToday(LocalDate.of(2026, 12, 23));
        JsonNode last = onlyNotification(anna);

        assertThat(last.path("issuedOn").asString()).isEqualTo("2026-12-22");
        assertThat(last.path("read").asBoolean()).isFalse();
        assertThat(storedNotifications())
                .as("höchstens eine neue Zeile (22.12.), keine für den 15.12.")
                .isLessThanOrEqualTo(before + 1);
    }

    @Test
    @DisplayName("Vertrag listNotifications, QZ-17: Meldung vom 22.12. bis 24.12. 23:59 Wien; 25.12. 00:30 Wien"
            + " (24.12. 23:30 UTC) keine; 30.11.2027 keine; 01.12.2027 neue für den 24.12.2027")
    void visibleUntilChristmasEve() {
        christmasPerson(anna, "Paula");

        clock.set(LocalDateTime.of(2026, 12, 24, 23, 59));
        assertThat(onlyNotification(anna).path("issuedOn").asString()).isEqualTo("2026-12-22");

        clock.setInstant(Instant.parse("2026-12-24T23:30:00Z"));
        assertThat(notifications(anna)).isEmpty();

        clock.setToday(LocalDate.of(2027, 11, 30));
        assertThat(notifications(anna)).isEmpty();

        clock.setToday(LocalDate.of(2027, 12, 1));
        JsonNode next = onlyNotification(anna);
        assertThat(next.path("issuedOn").asString()).isEqualTo("2027-12-01");
        assertThat(next.path("occasionDate").asString()).isEqualTo("2027-12-24");
    }

    @Test
    @DisplayName("Regel Backend: ohne zugewiesene Person keine Weihnachtsmeldung; Zuweisung am 03.12. → Meldung mit"
            + " issuedOn 01.12.; alle abgewählt → keine Meldung mehr")
    void onlyWithAssignedPersons() {
        String paula = personWithoutBirthday(anna, "Paula");
        clock.setToday(LocalDate.of(2026, 12, 1));
        assertThat(notifications(anna)).isEmpty();
        assertThat(unreadCount(anna)).isZero();

        clock.setToday(LocalDate.of(2026, 12, 3));
        ok(setOccasionPersons(anna, christmasId(anna), List.of(paula)), "zuweisen");

        assertThat(onlyNotification(anna).path("issuedOn").asString()).isEqualTo("2026-12-01");

        ok(setOccasionPersons(anna, christmasId(anna), List.of()), "abwählen");

        assertThat(notifications(anna)).isEmpty();
        assertThat(unreadCount(anna)).isZero();
    }
}
