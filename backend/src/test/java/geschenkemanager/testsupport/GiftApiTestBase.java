// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Grundlage der Tests für eigene Anlässe, Geschenke und Aufgaben: wie {@link PersonApiTestBase} (zwei Konten, vor
 * jedem Test keine Personen, keine Geschenke, keine eigenen Anlässe), dazu die {@link TestClock} und Hilfen, um
 * Personen, Anlässe und Einträge in einem bestimmten Status anzulegen.
 *
 * <p>Standard-„Heute“ ist Samstag, 21.11.2026 ({@link TestClock#DEFAULT}); Weihnachten ist also der 24.12.2026.
 */
public abstract class GiftApiTestBase extends PersonApiTestBase {

    public static final String GIFTS = ApiClient.API + "/gifts";

    /** Text der Standardaufgabe einer neuen Idee (ENT-01). */
    public static final String DEFAULT_TASK = "Besorgen";

    @Autowired
    protected TestClock clock;

    @Autowired
    private JdbcTemplate jdbc;

    /**
     * Zeilen in der Datenbank, deren Spalte {@code column} auf die ID zeigt, z. B. Aufgaben eines gelöschten
     * Eintrags. Nur für die Prüfung „keine verwaisten Datensätze“ (QZ-06), die über die API nicht sichtbar ist;
     * Tabellen- und Spaltennamen wie in der Migration (z. B. {@code task.gift_id}).
     */
    protected long countRows(String table, String column, String id) {
        Long count = jdbc.queryForObject(
                "select count(*) from " + table + " where " + column + " = ?", Long.class, UUID.fromString(id));
        return count == null ? 0 : count;
    }

    /**
     * Zeilen einer Tabelle, in deren Textform ({@code tabelle::text} in PostgreSQL) der Wert vorkommt, z. B. eine
     * UUID. Prüft „gelöscht, nicht nur ausgeblendet“ und „0 Datensätze“ (QZ-11), ohne Spaltennamen zu kennen.
     */
    protected long rowsMentioning(String table, String value) {
        Long count = jdbc.queryForObject(
                "select count(*) from " + table + " t where t::text like ?", Long.class, "%" + value + "%");
        return count == null ? 0 : count;
    }

    /**
     * Alle Tabellen des Schemas {@code public} (ohne die Historie von Flyway) mit Zeilen, in denen einer der Werte
     * vorkommt, als „tabelle: wert“. Leer = nirgends mehr gespeichert.
     */
    protected List<String> tablesMentioning(List<String> values) {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'",
                String.class);
        List<String> found = new ArrayList<>();
        for (String table : tables) {
            for (String value : values) {
                if (rowsMentioning(table, value) > 0) {
                    found.add(table + ": " + value);
                }
            }
        }
        return found;
    }

    /** Kennung eines Kontos aus der Tabelle {@code account}. */
    protected String accountId(String username) {
        return jdbc.queryForObject("select id::text from account where username = ?", String.class, username);
    }

    /** Für Prüfungen und Aufräumen direkt in der Datenbank, wo die API nichts zeigt. */
    protected JdbcTemplate jdbc() {
        return jdbc;
    }

    /** Heute laut Testuhr (Europe/Vienna). */
    protected LocalDate today() {
        return LocalDate.now(clock);
    }

    // ---------------------------------------------------------------- Adressen

    protected static String occasionPath(String occasionId) {
        return OCCASIONS + "/" + occasionId;
    }

    protected static String giftPath(String giftId) {
        return GIFTS + "/" + giftId;
    }

    protected static String tasksPath(String giftId) {
        return giftPath(giftId) + "/tasks";
    }

    protected static String taskPath(String giftId, String taskId) {
        return tasksPath(giftId) + "/" + taskId;
    }

    // ---------------------------------------------------------------- Personen

    /** Person mit Geburtstag, ohne Zuweisung zu Anlässen; gibt die ID zurück. */
    protected static String personWithBirthday(ApiClient client, String name, int day, int month, Integer year) {
        return createPerson(client, PersonBody.create(name, "Freund").birthday(day, month, year))
                .path("id")
                .asString();
    }

    /** Person ohne Geburtstag, ohne Zuweisung zu Anlässen; gibt die ID zurück. */
    protected static String personWithoutBirthday(ApiClient client, String name) {
        return createPerson(client, name, "Freund");
    }

    // ---------------------------------------------------------------- Anlässe

    /** Legt einen eigenen Anlass an und gibt die Antwort zurück; erwartet 201. */
    protected static JsonNode createOccasion(ApiClient client, OccasionBody body) {
        ApiResponse response = client.post(OCCASIONS, body.toMap());
        assertThat(response.status()).as("Anlass anlegen: %s", response).isEqualTo(201);
        return response.json();
    }

    /** Legt einen eigenen Anlass an und gibt seine ID zurück. */
    protected static String createOccasion(ApiClient client, String name, String date, String recurrence) {
        return createOccasion(client, OccasionBody.of(name, date, recurrence))
                .path("id")
                .asString();
    }

    /** {@code GET /occasions/{id}}; erwartet 200. */
    protected static JsonNode getOccasion(ApiClient client, String occasionId) {
        ApiResponse response = client.get(occasionPath(occasionId));
        assertThat(response.status()).as("Anlass lesen: %s", response).isEqualTo(200);
        return response.json();
    }

    /** Alle eigenen Anlässe des Kontos aus {@code GET /occasions}. */
    protected static List<JsonNode> customOccasions(ApiClient client) {
        return listOccasions(client).stream()
                .filter(o -> o.path("kind").asString().equals("CUSTOM"))
                .toList();
    }

    /** {@code PUT /occasions/{id}/persons}. */
    protected static ApiResponse setOccasionPersons(ApiClient client, String occasionId, List<String> personIds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("personIds", personIds);
        return client.put(occasionPath(occasionId) + "/persons", body);
    }

    /**
     * Prüft die Form eines Anlasses nach Schema {@code Occasion}: alle Pflichtfelder vorhanden, {@code date} und
     * {@code nextDate} Datum oder {@code null}, {@code personIds} eine Liste.
     */
    protected static void assertOccasionSchema(JsonNode occasion) {
        for (String key : List.of("id", "kind", "name", "date", "recurrence", "nextDate", "personIds")) {
            assertThat(occasion.has(key))
                    .as("%s vorhanden in %s", key, occasion)
                    .isTrue();
        }
        assertThat(UUID.fromString(occasion.path("id").asString())).isNotNull();
        assertThat(occasion.path("kind").asString()).isIn("BIRTHDAY", "CHRISTMAS", "CUSTOM");
        assertThat(occasion.path("recurrence").asString()).isIn("YEARLY", "ONCE");
        assertDateOrNull(occasion, "date");
        assertDateOrNull(occasion, "nextDate");
        assertThat(occasion.path("personIds").isArray())
                .as("personIds Liste in %s", occasion)
                .isTrue();
    }

    // ---------------------------------------------------------------- Einträge (Idee, Geschenk, vergangenes Geschenk)

    /** Legt einen Eintrag an und gibt die Antwort zurück; erwartet 201. */
    protected static JsonNode createGift(ApiClient client, GiftBody body) {
        ApiResponse response = client.post(GIFTS, body.toMap());
        assertThat(response.status()).as("Eintrag anlegen: %s", response).isEqualTo(201);
        return response.json();
    }

    /** Neue Idee nur mit Person und Titel (mit Standardaufgabe „Besorgen“). */
    protected static JsonNode createIdea(ApiClient client, String personId, String title) {
        return createGift(client, GiftBody.create(personId, title));
    }

    /** Neue Idee, „geplant für“ den Anlass. */
    protected static JsonNode createIdea(ApiClient client, String personId, String title, String occasionId) {
        return createGift(client, GiftBody.create(personId, title).occasionId(occasionId));
    }

    /** Idee anlegen und für den Anlass umwandeln → {@code IN_PROGRESS} mit offener Aufgabe „Besorgen“. */
    protected static JsonNode inProgressGift(ApiClient client, String personId, String title, String occasionId) {
        JsonNode idea = createIdea(client, personId, title);
        JsonNode gift = ok(convert(client, id(idea), occasionId), "umwandeln");
        assertThat(gift.path("status").asString()).isEqualTo("IN_PROGRESS");
        return gift;
    }

    /** Wie {@link #inProgressGift}, danach alle Aufgaben abgehakt → {@code READY}. */
    protected static JsonNode readyGift(ApiClient client, String personId, String title, String occasionId) {
        JsonNode gift = inProgressGift(client, personId, title, occasionId);
        for (JsonNode task : gift.path("tasks")) {
            gift = ok(updateTask(client, id(gift), id(task), task.path("text").asString(), true), "Aufgabe abhaken");
        }
        assertThat(gift.path("status").asString()).isEqualTo("READY");
        return gift;
    }

    /** Vergangenes Geschenk, direkt erfasst (E2.1) mit dem angegebenen Datum. */
    protected static JsonNode givenGift(ApiClient client, String personId, String title, String givenDate) {
        JsonNode gift = createGift(client, GiftBody.create(personId, title).givenDate(givenDate));
        assertThat(gift.path("status").asString()).isEqualTo("GIVEN");
        return gift;
    }

    /**
     * Ein Eintrag im angegebenen Status ({@code IDEA}, {@code IN_PROGRESS}, {@code READY}, {@code GIVEN}) für eine
     * neue Person ohne Geburtstag; Geschenke sind für Weihnachten, das vergangene Geschenk vom 01.11.2026.
     */
    protected static JsonNode giftInStatus(ApiClient client, String status) {
        String person = personWithoutBirthday(client, "Person " + status);
        return switch (status) {
            case "IDEA" -> createIdea(client, person, "Buch");
            case "IN_PROGRESS" -> inProgressGift(client, person, "Buch", christmasId(client));
            case "READY" -> readyGift(client, person, "Buch", christmasId(client));
            case "GIVEN" -> givenGift(client, person, "Buch", "2026-11-01");
            default -> throw new IllegalArgumentException(status);
        };
    }

    /** {@code GET /gifts/{id}}; erwartet 200. */
    protected static JsonNode getGift(ApiClient client, String giftId) {
        ApiResponse response = client.get(giftPath(giftId));
        assertThat(response.status()).as("Eintrag lesen: %s", response).isEqualTo(200);
        return response.json();
    }

    /** {@code GET /gifts} als Liste der {@code items}. */
    protected static List<JsonNode> listGifts(ApiClient client) {
        return items(client, GIFTS);
    }

    /** {@code GET /gifts?personId=…} als Liste der {@code items}. */
    protected static List<JsonNode> listGifts(ApiClient client, String personId) {
        return items(client, GIFTS + "?personId=" + personId);
    }

    /** Titel der Einträge in der gelieferten Reihenfolge. */
    protected static List<String> titles(List<JsonNode> gifts) {
        return gifts.stream().map(g -> g.path("title").asString()).toList();
    }

    // ---------------------------------------------------------------- Aktionen

    protected static ApiResponse convert(ApiClient client, String giftId, String occasionId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("occasionId", occasionId);
        return client.post(giftPath(giftId) + "/convert", body);
    }

    /** Body für {@code give}: alle drei Schlüssel, {@code null} wird als {@code null} gesendet. */
    protected static Map<String, Object> giveBody(String givenDate, Integer reaction, String occasionId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("givenDate", givenDate);
        body.put("reaction", reaction);
        body.put("occasionId", occasionId);
        return body;
    }

    protected static ApiResponse give(ApiClient client, String giftId, Map<String, Object> body) {
        return client.post(giftPath(giftId) + "/give", body);
    }

    protected static ApiResponse give(ApiClient client, String giftId, String givenDate) {
        return give(client, giftId, giveBody(givenDate, null, null));
    }

    protected static ApiResponse revert(ApiClient client, String giftId) {
        return client.post(giftPath(giftId) + "/revert");
    }

    // ---------------------------------------------------------------- Aufgaben

    protected static ApiResponse addTask(ApiClient client, String giftId, String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        return client.post(tasksPath(giftId), body);
    }

    protected static ApiResponse updateTask(ApiClient client, String giftId, String taskId, String text, Boolean done) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        body.put("done", done);
        return client.put(taskPath(giftId, taskId), body);
    }

    protected static ApiResponse deleteTask(ApiClient client, String giftId, String taskId) {
        return client.delete(taskPath(giftId, taskId));
    }

    /** Texte der Aufgaben in der gelieferten Reihenfolge. */
    protected static List<String> taskTexts(JsonNode gift) {
        List<String> texts = new ArrayList<>();
        gift.path("tasks").forEach(t -> texts.add(t.path("text").asString()));
        return texts;
    }

    /** Erledigt-Werte der Aufgaben in der gelieferten Reihenfolge. */
    protected static List<Boolean> taskDone(JsonNode gift) {
        List<Boolean> done = new ArrayList<>();
        gift.path("tasks").forEach(t -> done.add(t.path("done").asBoolean()));
        return done;
    }

    /** ID der Aufgabe an Position {@code index}. */
    protected static String taskId(JsonNode gift, int index) {
        return gift.path("tasks").get(index).path("id").asString();
    }

    // ---------------------------------------------------------------- Allgemein

    /** Feld {@code id} eines Objekts. */
    protected static String id(JsonNode node) {
        return node.path("id").asString();
    }

    /** Erwartet 200 und gibt den Body zurück. */
    protected static JsonNode ok(ApiResponse response, String what) {
        assertThat(response.status()).as("%s: %s", what, response).isEqualTo(200);
        return response.json();
    }

    /** {@code null} im JSON (Schlüssel vorhanden, Wert null). */
    protected static void assertNullField(JsonNode node, String field) {
        assertThat(node.has(field)).as("%s vorhanden in %s", field, node).isTrue();
        assertThat(node.path(field).isNull()).as("%s null in %s", field, node).isTrue();
    }

    /**
     * Prüft die Form eines Eintrags nach Schema {@code Gift}: alle Pflichtfelder vorhanden, mit passendem Typ;
     * {@code imageUrl} ist {@code null} oder die Adresse des Bildes dieses Eintrags mit {@code ?v={imageId}} (Regel
     * Backend), {@code tagIds} eine Liste von UUIDs ohne Doppelte.
     */
    protected static void assertGiftSchema(JsonNode gift) {
        for (String key : List.of(
                "id",
                "personId",
                "status",
                "title",
                "description",
                "url",
                "imageUrl",
                "occasionId",
                "occasionName",
                "plannedDate",
                "givenDate",
                "reaction",
                "tagIds",
                "tasks",
                "createdAt")) {
            assertThat(gift.has(key)).as("%s vorhanden in %s", key, gift).isTrue();
        }
        assertThat(UUID.fromString(gift.path("id").asString())).isNotNull();
        assertThat(UUID.fromString(gift.path("personId").asString())).isNotNull();
        assertThat(gift.path("status").asString()).isIn(Set.of("IDEA", "IN_PROGRESS", "READY", "GIVEN"));
        assertThat(gift.path("title").isString()).as("title in %s", gift).isTrue();
        assertTextOrNull(gift, "description");
        assertTextOrNull(gift, "url");
        assertTextOrNull(gift, "occasionName");
        assertThat(gift.path("imageUrl").isNull()
                        || gift.path("imageUrl")
                                .asString()
                                .matches("/api/v1/gifts/" + gift.path("id").asString() + "/image\\?v=[0-9a-f-]{36}"))
                .as("imageUrl null oder /api/v1/gifts/{id}/image?v={imageId} in %s", gift)
                .isTrue();
        assertThat(gift.path("occasionId").isNull()
                        || UUID.fromString(gift.path("occasionId").asString()) != null)
                .isTrue();
        assertDateOrNull(gift, "plannedDate");
        assertDateOrNull(gift, "givenDate");
        assertThat(gift.path("reaction").isNull() || gift.path("reaction").isIntegralNumber())
                .as("reaction Ganzzahl oder null in %s", gift)
                .isTrue();
        assertThat(gift.path("tagIds").isArray()).as("tagIds Liste in %s", gift).isTrue();
        List<String> tagIds = strings(gift.path("tagIds"));
        tagIds.forEach(t -> assertThat(UUID.fromString(t)).isNotNull());
        assertThat(tagIds).as("tagIds ohne Doppelte in %s", gift).doesNotHaveDuplicates();
        assertThat(gift.path("tasks").isArray()).as("tasks Liste in %s", gift).isTrue();
        for (JsonNode task : gift.path("tasks")) {
            assertThat(UUID.fromString(task.path("id").asString())).isNotNull();
            assertThat(task.path("text").isString()).as("text in %s", task).isTrue();
            assertThat(task.path("done").isBoolean()).as("done in %s", task).isTrue();
        }
        assertThat(OffsetDateTime.parse(gift.path("createdAt").asString())).isNotNull();
    }

    private static void assertDateOrNull(JsonNode node, String field) {
        assertThat(node.path(field).isNull() || node.path(field).asString().matches("\\d{4}-\\d{2}-\\d{2}"))
                .as("%s Datum oder null in %s", field, node)
                .isTrue();
    }

    private static void assertTextOrNull(JsonNode node, String field) {
        assertThat(node.path(field).isNull() || node.path(field).isString())
                .as("%s Text oder null in %s", field, node)
                .isTrue();
    }

    private static List<JsonNode> items(ApiClient client, String path) {
        ApiResponse response = client.get(path);
        assertThat(response.status()).as("Liste lesen: %s", response).isEqualTo(200);
        List<JsonNode> items = new ArrayList<>();
        response.json().path("items").forEach(items::add);
        return items;
    }
}
