// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.occasion.Occasion;
import geschenkemanager.person.Birthday;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Liest und schreibt Einträge (Tabelle {@code gift}), ihre Aufgaben ({@code task}) und ihre Tags ({@code gift_tag}).
 *
 * <p>Jede Abfrage nach Einträgen nennt das Konto (QZ-08). Aufgaben werden nur über einen Eintrag erreicht, der vorher
 * im eigenen Konto gefunden wurde.
 */
@Repository
class GiftRepository {

    /**
     * Ein Eintrag mit allem, was für die Antwort nötig ist: dazu der Anlass (falls einer gesetzt ist) und der
     * Geburtstag der Person, aus denen der nächste Termin berechnet wird. {@code imageId} ist die Kennung des Bildes
     * oder {@code null}; die Datei dazu liegt im Bildverzeichnis.
     */
    record Row(
            UUID id,
            UUID personId,
            Phase phase,
            String title,
            String description,
            String url,
            UUID imageId,
            Occasion occasion,
            String keptOccasionName,
            LocalDate givenDate,
            Integer reaction,
            OffsetDateTime createdAt,
            Birthday personBirthday) {}

    /** Geprüfte Inhalte eines Eintrags, die beim Anlegen und Ändern gespeichert werden. */
    record Content(String title, String description, String url, UUID occasionId) {}

    private static final String SELECT = """
            select g.*, p.birth_day, p.birth_month, p.birth_year,
                   o.kind as o_kind, o.name as o_name, o.date as o_date, o.recurrence as o_recurrence
            from gift g
            join person p on p.id = g.person_id
            left join occasion o on o.id = g.occasion_id
            """;

    private final JdbcClient jdbc;

    GiftRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- Einträge lesen

    /** Alle Einträge des Kontos, auf Wunsch nur die einer Person. */
    List<Row> findAll(UUID accountId, UUID personId) {
        String filter = personId == null ? "" : " and g.person_id = :personId";
        JdbcClient.StatementSpec query =
                jdbc.sql(SELECT + "where g.account_id = :accountId" + filter).param("accountId", accountId);
        if (personId != null) {
            query = query.param("personId", personId);
        }
        return query.query((row, number) -> row(row)).list();
    }

    /** Ein Eintrag des Kontos. */
    Optional<Row> find(UUID accountId, UUID id) {
        return jdbc.sql(SELECT + "where g.account_id = :accountId and g.id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> row(row))
                .optional();
    }

    /**
     * Ein Eintrag des Kontos, gesperrt bis zum Ende der Transaktion: Zwei gleichzeitige Änderungen am selben Eintrag
     * (z. B. die letzten beiden Aufgaben einer Idee löschen) laufen so nacheinander und sehen jeweils den neuesten
     * Stand.
     *
     * <p>Vorher wird die Person zum Lesen gesperrt: Ihren Geburtstag kann dann niemand entfernen, während hier ein
     * Geschenk für den Geburtstag entsteht. Die Reihenfolge ist überall dieselbe (Person, dann Eintrag, dann Anlass),
     * damit sich zwei Anfragen nicht gegenseitig blockieren.
     */
    Optional<Row> lock(UUID accountId, UUID id) {
        jdbc.sql("""
                select p.id from person p join gift g on g.person_id = p.id
                where g.account_id = :accountId and g.id = :id
                for share of p
                """)
                .param("accountId", accountId)
                .param("id", id)
                .query(UUID.class)
                .optional();
        return jdbc.sql(SELECT + "where g.account_id = :accountId and g.id = :id for update of g")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> row(row))
                .optional();
    }

    /**
     * Person des Kontos, für die ein Eintrag sein soll, mit ihrem Geburtstag.
     *
     * @param id Kennung
     * @param birthday Geburtstag oder {@code null}
     */
    record Recipient(UUID id, Birthday birthday) {}

    /** Die Person des Kontos; leer, wenn es sie dort nicht gibt. */
    Optional<Recipient> findRecipient(UUID accountId, UUID personId) {
        return recipient(accountId, personId, "");
    }

    /** Wie {@link #findRecipient}, aber zum Lesen gesperrt: Sie lässt sich bis zum Ende der Transaktion nicht löschen. */
    Optional<Recipient> lockRecipient(UUID accountId, UUID personId) {
        return recipient(accountId, personId, " for share");
    }

    private Optional<Recipient> recipient(UUID accountId, UUID personId, String lock) {
        return jdbc.sql("select * from person where account_id = :accountId and id = :id" + lock)
                .param("accountId", accountId)
                .param("id", personId)
                .query((row, number) -> new Recipient(row.getObject("id", UUID.class), birthday(row)))
                .optional();
    }

    // ---------------------------------------------------------------- Einträge schreiben

    void insert(
            UUID accountId,
            UUID id,
            UUID personId,
            Phase phase,
            Content content,
            LocalDate givenDate,
            Integer reaction,
            OffsetDateTime createdAt) {
        jdbc.sql("""
                insert into gift (id, account_id, person_id, phase, title, description, url, occasion_id,
                                  given_date, reaction, created_at)
                values (:id, :accountId, :personId, :phase, :title, :description, :url, :occasionId,
                        :givenDate, :reaction, :createdAt)
                """)
                .param("id", id)
                .param("accountId", accountId)
                .param("personId", personId)
                .param("phase", phase.name())
                .param("title", content.title())
                .param("description", content.description())
                .param("url", content.url())
                .param("occasionId", content.occasionId())
                .param("givenDate", givenDate)
                .param("reaction", reaction)
                .param("createdAt", createdAt)
                .update();
    }

    /**
     * Ändert den Inhalt; die Phase bleibt. Zeigt der Eintrag danach auf einen Anlass, gilt dessen Name; ein früher
     * aufbewahrter Name eines gelöschten Anlasses wird dann nicht mehr gebraucht.
     */
    void update(UUID id, Content content, LocalDate givenDate, Integer reaction) {
        jdbc.sql("""
                update gift
                set title = :title, description = :description, url = :url, occasion_id = :occasionId,
                    given_date = :givenDate, reaction = :reaction,
                    occasion_name = case when :keepOccasionName then occasion_name end
                where id = :id
                """)
                .param("id", id)
                .param("keepOccasionName", content.occasionId() == null)
                .param("title", content.title())
                .param("description", content.description())
                .param("url", content.url())
                .param("occasionId", content.occasionId())
                .param("givenDate", givenDate)
                .param("reaction", reaction)
                .update();
    }

    /** Idee → Geschenk für den Anlass. */
    void convert(UUID id, UUID occasionId) {
        jdbc.sql("update gift set phase = 'GIFT', occasion_id = :occasionId where id = :id")
                .param("id", id)
                .param("occasionId", occasionId)
                .update();
    }

    /** → vergangenes Geschenk. */
    void give(UUID id, LocalDate givenDate, Integer reaction, UUID occasionId) {
        jdbc.sql("""
                update gift set phase = 'GIVEN', given_date = :givenDate, reaction = :reaction, occasion_id = :occasionId
                where id = :id
                """)
                .param("id", id)
                .param("givenDate", givenDate)
                .param("reaction", reaction)
                .param("occasionId", occasionId)
                .update();
    }

    /**
     * Geschenk → Idee (Vertrag revertGift): Der Anlass wird gelöst, alle Aufgaben sind wieder offen; hat das Geschenk
     * keine Aufgabe, bekommt es „Besorgen“.
     */
    void revertToIdea(UUID id) {
        jdbc.sql("update task set done = false where gift_id = :id")
                .param("id", id)
                .update();
        if (countTasks(id) == 0) {
            insertTask(id, Task.DEFAULT_TEXT);
        }
        jdbc.sql("update gift set phase = 'IDEA', occasion_id = null where id = :id")
                .param("id", id)
                .update();
    }

    /** Löscht den Eintrag; Aufgaben und Tags über die Löschregel der Datenbank mit. {@code false}, wenn es ihn nicht gibt. */
    boolean delete(UUID accountId, UUID id) {
        int rows = jdbc.sql("delete from gift where account_id = :accountId and id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .update();
        return rows == 1;
    }

    // ---------------------------------------------------------------- Bilder

    /** Setzt das Bild des Eintrags; {@code null} entfernt es. */
    void setImage(UUID id, UUID imageId) {
        jdbc.sql("update gift set image_id = :imageId where id = :id")
                .param("id", id)
                .param("imageId", imageId)
                .update();
    }

    /** Je Eintrag des Kontos mit Bild die Kennung des Bildes. */
    Map<UUID, UUID> imageIdsByGift(UUID accountId) {
        Map<UUID, UUID> result = new HashMap<>();
        jdbc.sql("select id, image_id from gift where account_id = :accountId and image_id is not null")
                .param("accountId", accountId)
                .query(row -> {
                    result.put(row.getObject("id", UUID.class), row.getObject("image_id", UUID.class));
                });
        return result;
    }

    /** Die Bilder aller Einträge einer Person. */
    List<UUID> imageIdsOfPerson(UUID accountId, UUID personId) {
        return jdbc.sql("""
                select image_id from gift
                where account_id = :accountId and person_id = :personId and image_id is not null
                """)
                .param("accountId", accountId)
                .param("personId", personId)
                .query(UUID.class)
                .list();
    }

    // ---------------------------------------------------------------- Einträge, die an einem Anlass hängen

    /**
     * Sperrt alle Einträge, die auf den Anlass zeigen, und gibt die in dieser Phase zurück. Wird ein Eintrag gerade
     * von einer anderen Anfrage geändert (z. B. verschenkt), wartet die Abfrage und sieht danach seinen neuen Stand.
     */
    List<UUID> lockWithOccasion(UUID accountId, UUID occasionId, Phase phase) {
        return jdbc.sql("""
                select id from gift where account_id = :accountId and occasion_id = :occasionId and phase = :phase
                for update
                """)
                .param("accountId", accountId)
                .param("occasionId", occasionId)
                .param("phase", phase.name())
                .query(UUID.class)
                .list();
    }

    /** Sperrt alle Einträge, die auf den Anlass zeigen, egal in welcher Phase. */
    void lockAllWithOccasion(UUID accountId, UUID occasionId) {
        jdbc.sql("select id from gift where account_id = :accountId and occasion_id = :occasionId for update")
                .param("accountId", accountId)
                .param("occasionId", occasionId)
                .query(UUID.class)
                .list();
    }

    /** Ideen verlieren „geplant für“ diesen Anlass. */
    void releaseOccasionOfIdeas(UUID accountId, UUID occasionId) {
        jdbc.sql("""
                update gift set occasion_id = null
                where account_id = :accountId and occasion_id = :occasionId and phase = 'IDEA'
                """)
                .param("accountId", accountId)
                .param("occasionId", occasionId)
                .update();
    }

    /** Vergangene Geschenke lösen sich vom Anlass und behalten seinen Namen. */
    void releaseOccasionOfGiven(UUID accountId, UUID occasionId, String occasionName) {
        jdbc.sql("""
                update gift set occasion_id = null, occasion_name = :occasionName
                where account_id = :accountId and occasion_id = :occasionId and phase = 'GIVEN'
                """)
                .param("accountId", accountId)
                .param("occasionId", occasionId)
                .param("occasionName", occasionName)
                .update();
    }

    /** Ob die Person ein Geschenk (in Arbeit oder fertig) für den Anlass Geburtstag hat. */
    boolean hasGiftForBirthday(UUID accountId, UUID personId) {
        return jdbc.sql("""
                select exists (
                    select 1 from gift g join occasion o on o.id = g.occasion_id
                    where g.account_id = :accountId and g.person_id = :personId
                      and g.phase = 'GIFT' and o.kind = 'BIRTHDAY')
                """)
                .param("accountId", accountId)
                .param("personId", personId)
                .query(Boolean.class)
                .single();
    }

    /** Ideen der Person für den Anlass Geburtstag verlieren „geplant für“. */
    void releaseBirthdayOfIdeas(UUID accountId, UUID personId) {
        jdbc.sql("""
                update gift set occasion_id = null
                where account_id = :accountId and person_id = :personId and phase = 'IDEA'
                  and occasion_id in (select id from occasion where account_id = :accountId and kind = 'BIRTHDAY')
                """).param("accountId", accountId).param("personId", personId).update();
    }

    // ---------------------------------------------------------------- Aufgaben

    /** Aufgaben aller Einträge des Kontos, je Eintrag in der Reihenfolge des Anlegens. */
    Map<UUID, List<Task>> tasksByGift(UUID accountId) {
        Map<UUID, List<Task>> result = new HashMap<>();
        jdbc.sql("""
                select t.* from task t join gift g on g.id = t.gift_id
                where g.account_id = :accountId
                order by t.seq
                """).param("accountId", accountId).query(row -> {
            result.computeIfAbsent(row.getObject("gift_id", UUID.class), id -> new ArrayList<>())
                    .add(task(row));
        });
        return result;
    }

    /** Aufgaben eines Eintrags in der Reihenfolge des Anlegens. */
    List<Task> tasks(UUID giftId) {
        return jdbc.sql("select * from task where gift_id = :giftId order by seq")
                .param("giftId", giftId)
                .query((row, number) -> task(row))
                .list();
    }

    /** Eine Aufgabe dieses Eintrags; eine Aufgabe eines anderen Eintrags wird nicht gefunden. */
    Optional<Task> findTask(UUID giftId, UUID taskId) {
        return jdbc.sql("select * from task where gift_id = :giftId and id = :taskId")
                .param("giftId", giftId)
                .param("taskId", taskId)
                .query((row, number) -> task(row))
                .optional();
    }

    /** Hängt eine offene Aufgabe hinten an. */
    void insertTask(UUID giftId, String text) {
        jdbc.sql("insert into task (id, gift_id, text, done) values (:id, :giftId, :text, false)")
                .param("id", UUID.randomUUID())
                .param("giftId", giftId)
                .param("text", text)
                .update();
    }

    void updateTask(UUID taskId, String text, boolean done) {
        jdbc.sql("update task set text = :text, done = :done where id = :taskId")
                .param("taskId", taskId)
                .param("text", text)
                .param("done", done)
                .update();
    }

    void deleteTask(UUID taskId) {
        jdbc.sql("delete from task where id = :taskId").param("taskId", taskId).update();
    }

    int countTasks(UUID giftId) {
        return jdbc.sql("select count(*) from task where gift_id = :giftId")
                .param("giftId", giftId)
                .query(Integer.class)
                .single();
    }

    // ---------------------------------------------------------------- Tags

    /** Tags aller Einträge des Kontos, je Eintrag in der Reihenfolge von {@code GET /tags}; Einträge ohne Tag fehlen. */
    Map<UUID, List<UUID>> tagIdsByGift(UUID accountId) {
        Map<UUID, List<UUID>> result = new HashMap<>();
        jdbc.sql("""
                select gt.gift_id, gt.tag_id
                from gift_tag gt
                join gift g on g.id = gt.gift_id
                join tag t on t.id = gt.tag_id
                where g.account_id = :accountId
                order by t.position
                """).param("accountId", accountId).query(row -> {
            result.computeIfAbsent(row.getObject("gift_id", UUID.class), id -> new ArrayList<>())
                    .add(row.getObject("tag_id", UUID.class));
        });
        return result;
    }

    /** Tags eines Eintrags in der Reihenfolge von {@code GET /tags}. */
    List<UUID> tagIds(UUID giftId) {
        return jdbc.sql("""
                select gt.tag_id from gift_tag gt join tag t on t.id = gt.tag_id
                where gt.gift_id = :giftId
                order by t.position
                """).param("giftId", giftId).query(UUID.class).list();
    }

    /** Ersetzt die Tags des Eintrags durch genau diese. */
    void replaceTags(UUID giftId, List<UUID> tagIds) {
        jdbc.sql("delete from gift_tag where gift_id = :giftId")
                .param("giftId", giftId)
                .update();
        for (UUID tagId : tagIds) {
            jdbc.sql("insert into gift_tag (gift_id, tag_id) values (:giftId, :tagId)")
                    .param("giftId", giftId)
                    .param("tagId", tagId)
                    .update();
        }
    }

    // ---------------------------------------------------------------- Zeilen umwandeln

    private static Row row(ResultSet row) throws SQLException {
        UUID occasionId = row.getObject("occasion_id", UUID.class);
        Occasion occasion = occasionId == null
                ? null
                : Occasion.fromColumns(
                        occasionId,
                        row.getString("o_kind"),
                        row.getString("o_name"),
                        row.getObject("o_date", LocalDate.class),
                        row.getString("o_recurrence"));
        return new Row(
                row.getObject("id", UUID.class),
                row.getObject("person_id", UUID.class),
                Phase.valueOf(row.getString("phase")),
                row.getString("title"),
                row.getString("description"),
                row.getString("url"),
                row.getObject("image_id", UUID.class),
                occasion,
                row.getString("occasion_name"),
                row.getObject("given_date", LocalDate.class),
                row.getObject("reaction", Integer.class),
                row.getObject("created_at", OffsetDateTime.class).withOffsetSameInstant(ZoneOffset.UTC),
                birthday(row));
    }

    /** Geburtstag aus den Spalten der Tabelle {@code person}; {@code null} ohne Geburtstag. */
    private static Birthday birthday(ResultSet row) throws SQLException {
        Integer day = row.getObject("birth_day", Integer.class);
        return day == null
                ? null
                : new Birthday(
                        day, row.getObject("birth_month", Integer.class), row.getObject("birth_year", Integer.class));
    }

    private static Task task(ResultSet row) throws SQLException {
        return new Task(row.getObject("id", UUID.class), row.getString("text"), row.getBoolean("done"));
    }
}
