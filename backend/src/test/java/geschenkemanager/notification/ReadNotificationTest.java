// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.NotificationApiTestBase;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Gelesen und Zähler (E6.5; Vertrag markNotificationRead, getUnreadCount): Der Zähler erzeugt fällige Meldungen wie
 * der Abruf und zählt nur sichtbare, ungelesene. Als gelesen markieren antwortet 204, auch ein zweites Mal; eine
 * fremde oder nicht (mehr) sichtbare Meldung → 404 (Regel Backend).
 */
@IntegrationTest
@DisplayName("Benachrichtigungen: gelesen und Zähler")
class ReadNotificationTest extends NotificationApiTestBase {

    @Test
    @DisplayName("E6.5: Zähler als erster Aufruf erzeugt die Meldung (1); read → 204 ohne Body, read true, Zähler 0;"
            + " zweites read → 204, bleibt gelesen")
    void markRead() {
        birthdayPerson(anna, "Max", 10, 12, 1990);
        assertThat(unreadCount(anna)).isEqualTo(1);
        JsonNode notification = onlyNotification(anna);

        ApiResponse response = markRead(anna, id(notification));

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        assertThat(onlyNotification(anna).path("read").asBoolean()).isTrue();
        assertThat(unreadCount(anna)).isZero();
        assertThat(markRead(anna, id(notification)).status()).isEqualTo(204);
        assertThat(onlyNotification(anna).path("read").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("QZ-08, Vertrag markNotificationRead NOT_FOUND: Meldung eines anderen Kontos → 404, bleibt dort"
            + " ungelesen und erscheint nicht in der eigenen Liste; unbekannte ID → 404")
    void otherAccountOrUnknown() {
        birthdayPerson(bert, "Berts Max", 10, 12, 1990);
        JsonNode bertsNotification = onlyNotification(bert);

        assertProblem(markRead(anna, id(bertsNotification)), 404, "NOT_FOUND");
        assertProblem(markRead(anna, UUID.randomUUID().toString()), 404, "NOT_FOUND");

        assertThat(notifications(anna)).isEmpty();
        assertThat(unreadCount(bert)).isEqualTo(1);
    }

    @Test
    @DisplayName("Regel Backend: nach dem Termin ist die Meldung nicht mehr sichtbar → nicht im Zähler (obwohl"
            + " ungelesen), read → 404")
    void pastNotificationIsNotCountedAndNotReadable() {
        birthdayPerson(anna, "Max", 25, 11, 1990);
        JsonNode notification = onlyNotification(anna);
        assertThat(unreadCount(anna)).isEqualTo(1);

        clock.setToday(LocalDate.of(2026, 11, 26));

        assertThat(unreadCount(anna)).isZero();
        assertProblem(markRead(anna, id(notification)), 404, "NOT_FOUND");
    }
}
