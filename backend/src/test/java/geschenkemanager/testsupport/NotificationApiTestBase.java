// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

/**
 * Grundlage der Tests für Benachrichtigungen (E6, E7, ENT-04): wie {@link GiftApiTestBase}, dazu vor jedem Test keine
 * gespeicherten Benachrichtigungen.
 *
 * <p>Benachrichtigungen werden gespeichert. Die zu Weihnachten hängen an keiner Person und überleben deshalb das
 * Aufräumen der Personen; ein Test mit späterer Uhr ließe sonst Meldungen für den nächsten Test zurück. Deshalb leert
 * diese Klasse die Tabelle {@code notification} (Name wie im Plan V4) direkt in der Datenbank.
 */
public abstract class NotificationApiTestBase extends GiftApiTestBase {

    public static final String NOTIFICATIONS = ApiClient.API + "/notifications";

    public static final String UNREAD_COUNT = NOTIFICATIONS + "/unread-count";

    @BeforeEach
    void deleteStoredNotifications() {
        jdbc().update("delete from notification");
    }

    /** Gespeicherte Meldungen aller Konten; vor jedem Test 0 (siehe {@link #deleteStoredNotifications()}). */
    protected long storedNotifications() {
        Long count = jdbc().queryForObject("select count(*) from notification", Long.class);
        return count == null ? 0 : count;
    }

    // ---------------------------------------------------------------- Abruf

    /** {@code GET /notifications} als Liste der {@code items}; prüft die Form jeder Meldung. */
    protected static List<JsonNode> notifications(ApiClient client) {
        ApiResponse response = client.get(NOTIFICATIONS);
        assertThat(response.status())
                .as("Benachrichtigungen lesen: %s", response)
                .isEqualTo(200);
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        items.forEach(NotificationApiTestBase::assertNotificationSchema);
        return items;
    }

    /** Die einzige sichtbare Meldung; schlägt fehl, wenn es keine oder mehrere sind. */
    protected static JsonNode onlyNotification(ApiClient client) {
        List<JsonNode> items = notifications(client);
        assertThat(items).as("genau eine Benachrichtigung").hasSize(1);
        return items.getFirst();
    }

    /** {@code GET /notifications/unread-count}. */
    protected static int unreadCount(ApiClient client) {
        ApiResponse response = client.get(UNREAD_COUNT);
        assertThat(response.status()).as("Zähler lesen: %s", response).isEqualTo(200);
        assertThat(response.json().path("count").isIntegralNumber())
                .as("count Ganzzahl in %s", response)
                .isTrue();
        return response.json().path("count").asInt();
    }

    /** {@code POST /notifications/{id}/read}. */
    protected static ApiResponse markRead(ApiClient client, String notificationId) {
        return client.post(NOTIFICATIONS + "/" + notificationId + "/read");
    }

    // ---------------------------------------------------------------- Personen mit Zuweisung

    /** Person mit Geburtstag, dem Anlass Geburtstag zugewiesen; gibt die ID zurück. */
    protected static String birthdayPerson(ApiClient client, String name, int day, int month, Integer year) {
        return createPerson(
                        client,
                        PersonBody.create(name, "Freund")
                                .birthday(day, month, year)
                                .occasionIds(List.of(birthdayId(client))))
                .path("id")
                .asString();
    }

    /** Person ohne Geburtstag, dem Anlass Weihnachten zugewiesen; gibt die ID zurück. */
    protected static String christmasPerson(ApiClient client, String name) {
        return createPerson(client, PersonBody.create(name, "Freund").occasionIds(List.of(christmasId(client))))
                .path("id")
                .asString();
    }

    // ---------------------------------------------------------------- Inhalt einer Meldung

    /** Die Zeile in {@code entries} für eine Person. */
    protected static JsonNode entryOf(JsonNode notification, String personId) {
        for (JsonNode entry : notification.path("entries")) {
            if (entry.path("personId").asString().equals(personId)) {
                return entry;
            }
        }
        throw new AssertionError("keine Zeile für " + personId + " in " + notification);
    }

    /** IDs der Personen in {@code entries}. */
    protected static List<String> entryPersonIds(JsonNode notification) {
        List<String> ids = new ArrayList<>();
        notification.path("entries").forEach(e -> ids.add(e.path("personId").asString()));
        return ids;
    }

    /** IDs der Einträge in {@code entries[].gifts} einer Zeile. */
    protected static List<String> giftIds(JsonNode entry) {
        List<String> ids = new ArrayList<>();
        entry.path("gifts").forEach(g -> ids.add(g.path("id").asString()));
        return ids;
    }

    /** Die Zeile eines Eintrags in {@code entries[].gifts}. */
    protected static JsonNode giftOf(JsonNode entry, String giftId) {
        for (JsonNode gift : entry.path("gifts")) {
            if (gift.path("id").asString().equals(giftId)) {
                return gift;
            }
        }
        throw new AssertionError("kein Eintrag " + giftId + " in " + entry);
    }

    /**
     * Prüft die Form einer Meldung nach Schema {@code Notification}: alle Pflichtfelder mit passendem Typ, je Zeile in
     * {@code entries} Person, Name, {@code bestState} und die Einträge mit {@code id}, {@code title}, {@code status},
     * {@code occasionName}.
     */
    protected static void assertNotificationSchema(JsonNode notification) {
        for (String key : List.of("id", "type", "issuedOn", "occasionDate", "occasionName", "read", "entries")) {
            assertThat(notification.has(key))
                    .as("%s vorhanden in %s", key, notification)
                    .isTrue();
        }
        assertThat(UUID.fromString(notification.path("id").asString())).isNotNull();
        assertThat(notification.path("type").asString()).isIn("BIRTHDAY", "CHRISTMAS_WEEKLY");
        assertThat(notification.path("issuedOn").asString()).matches("\\d{4}-\\d{2}-\\d{2}");
        assertThat(notification.path("occasionDate").asString()).matches("\\d{4}-\\d{2}-\\d{2}");
        assertThat(notification.path("occasionName").isString()).isTrue();
        assertThat(notification.path("read").isBoolean()).isTrue();
        assertThat(notification.path("entries").isArray()).isTrue();
        for (JsonNode entry : notification.path("entries")) {
            assertThat(UUID.fromString(entry.path("personId").asString())).isNotNull();
            assertThat(entry.path("personName").isString())
                    .as("personName in %s", entry)
                    .isTrue();
            assertThat(entry.path("bestState").asString())
                    .isIn(Set.of("NONE", "IDEA", "IN_PROGRESS", "READY", "GIVEN"));
            assertThat(entry.path("gifts").isArray()).as("gifts in %s", entry).isTrue();
            for (JsonNode gift : entry.path("gifts")) {
                assertThat(UUID.fromString(gift.path("id").asString())).isNotNull();
                assertThat(gift.path("title").isString())
                        .as("title in %s", gift)
                        .isTrue();
                assertThat(gift.path("status").asString()).isIn(Set.of("IDEA", "IN_PROGRESS", "READY", "GIVEN"));
                assertThat(gift.has("occasionName"))
                        .as("occasionName vorhanden in %s", gift)
                        .isTrue();
            }
        }
    }
}
