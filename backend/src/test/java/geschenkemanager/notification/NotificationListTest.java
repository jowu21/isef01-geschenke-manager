// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.NotificationApiTestBase;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Liste der Benachrichtigungen (Vertrag listNotifications, ENT-04): Erzeugung beim Abruf ist idempotent, gespeichert
 * wird je Termin eine Meldung; {@code issuedOn} beim Geburtstag ist der erste Lauftag (Regel Backend). Sortierung nach
 * {@code occasionDate} aufsteigend, dann {@code issuedOn} absteigend.
 */
@IntegrationTest
@DisplayName("Benachrichtigungen: Liste")
class NotificationListTest extends NotificationApiTestBase {

    @Test
    @DisplayName("ENT-04: wiederholter Abruf und Zähler erzeugen nichts doppelt (gleiche ID, eine gespeicherte Zeile);"
            + " issuedOn bleibt der erste Tag, auch Tage später")
    void generationIsIdempotent() {
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);

        JsonNode first = onlyNotification(anna);
        assertThat(unreadCount(anna)).isEqualTo(1);
        JsonNode second = onlyNotification(anna);
        clock.setToday(LocalDate.of(2026, 11, 25));
        JsonNode later = onlyNotification(anna);

        assertThat(second).isEqualTo(first);
        assertThat(id(later)).isEqualTo(id(first));
        assertThat(later.path("issuedOn").asString()).isEqualTo("2026-11-21");
        assertThat(rowsMentioning("notification", max))
                .as("gespeicherte Meldungen der Person")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Vertrag listNotifications: sortiert nach occasionDate aufsteigend, bei gleichem Termin nach issuedOn"
            + " absteigend; Geburtstag heute zuerst, Weihnachten zuletzt")
    void sortedByOccasionDateThenIssuedOnDescending() {
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);
        notifications(anna);

        clock.setToday(LocalDate.of(2026, 11, 23));
        String eva = birthdayPerson(anna, "Eva", 10, 12, 1990);
        String otto = birthdayPerson(anna, "Otto", 1, 12, 1990);
        notifications(anna);

        clock.setToday(LocalDate.of(2026, 12, 1));
        String paula = christmasPerson(anna, "Paula");

        List<JsonNode> items = notifications(anna);

        assertThat(items).extracting(n -> entryPersonIds(n).getFirst()).containsExactly(otto, eva, max, paula);
        assertThat(items)
                .extracting(n -> n.path("issuedOn").asString())
                .containsExactly("2026-11-23", "2026-11-23", "2026-11-21", "2026-12-01");
    }
}
