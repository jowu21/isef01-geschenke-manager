// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Liest und schreibt Personen (Tabelle {@code person}), ihre Zuweisungen zu Anlässen ({@code person_occasion}) und
 * ihre Tags ({@code person_tag}).
 *
 * <p>Jede Abfrage nennt das Konto: Eine Person eines anderen Kontos wird nicht gefunden, nicht geändert und nicht
 * gelöscht, auch wenn jemand ihre Kennung kennt (QZ-08).
 */
@Repository
class PersonRepository {

    private final JdbcClient jdbc;

    PersonRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Eine Zeile der Tabelle {@code person}; der Geburtstag steht in drei Spalten, die leer sein können. */
    record Row(UUID id, String name, String relation, Birthday birthday, String note) {}

    List<Row> findAll(UUID accountId) {
        return jdbc.sql("select * from person where account_id = :accountId")
                .param("accountId", accountId)
                .query((row, number) -> row(row))
                .list();
    }

    Optional<Row> find(UUID accountId, UUID id) {
        return jdbc.sql("select * from person where account_id = :accountId and id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> row(row))
                .optional();
    }

    /** Wie {@link #find}, aber bis zum Ende der Transaktion zum Ändern gesperrt. */
    Optional<Row> lock(UUID accountId, UUID id) {
        return jdbc.sql("select * from person where account_id = :accountId and id = :id for update")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> row(row))
                .optional();
    }

    /**
     * Je Person des Kontos ihre Anlässe: Geburtstag, Weihnachten, dann eigene nach Name; Personen ohne Anlass
     * fehlen.
     */
    Map<UUID, List<UUID>> occasionIdsByPerson(UUID accountId) {
        Map<UUID, List<UUID>> result = new HashMap<>();
        jdbc.sql("""
                select po.person_id, po.occasion_id
                from person_occasion po
                join occasion o on o.id = po.occasion_id
                where o.account_id = :accountId
                order by case o.kind when 'BIRTHDAY' then 0 when 'CHRISTMAS' then 1 else 2 end, o.name, o.id
                """).param("accountId", accountId).query(row -> {
            result.computeIfAbsent(row.getObject("person_id", UUID.class), id -> new ArrayList<>())
                    .add(row.getObject("occasion_id", UUID.class));
        });
        return result;
    }

    /** Je Person des Kontos ihre Tags in der Reihenfolge von {@code GET /tags}; Personen ohne Tag fehlen. */
    Map<UUID, List<UUID>> tagIdsByPerson(UUID accountId) {
        Map<UUID, List<UUID>> result = new HashMap<>();
        jdbc.sql("""
                select pt.person_id, pt.tag_id
                from person_tag pt
                join person p on p.id = pt.person_id
                join tag t on t.id = pt.tag_id
                where p.account_id = :accountId
                order by t.position
                """).param("accountId", accountId).query(row -> {
            result.computeIfAbsent(row.getObject("person_id", UUID.class), id -> new ArrayList<>())
                    .add(row.getObject("tag_id", UUID.class));
        });
        return result;
    }

    void insert(UUID accountId, UUID id, PersonData data) {
        jdbc.sql("""
                insert into person (id, account_id, name, relation, birth_day, birth_month, birth_year, note)
                values (:id, :accountId, :name, :relation, :birthDay, :birthMonth, :birthYear, :note)
                """)
                .param("id", id)
                .param("accountId", accountId)
                .params(columns(data))
                .update();
    }

    /** Ändert die Person; {@code false}, wenn es sie in diesem Konto nicht gibt. */
    boolean update(UUID accountId, UUID id, PersonData data) {
        int rows = jdbc.sql("""
                update person
                set name = :name, relation = :relation, birth_day = :birthDay, birth_month = :birthMonth,
                    birth_year = :birthYear, note = :note
                where account_id = :accountId and id = :id
                """)
                .param("id", id)
                .param("accountId", accountId)
                .params(columns(data))
                .update();
        return rows == 1;
    }

    /** Ersetzt die Zuweisungen der Person durch genau diese Anlässe. */
    void replaceOccasions(UUID personId, List<UUID> occasionIds) {
        jdbc.sql("delete from person_occasion where person_id = :personId")
                .param("personId", personId)
                .update();
        for (UUID occasionId : occasionIds) {
            jdbc.sql("insert into person_occasion (person_id, occasion_id) values (:personId, :occasionId)")
                    .param("personId", personId)
                    .param("occasionId", occasionId)
                    .update();
        }
    }

    /** Ersetzt die Tags der Person durch genau diese. */
    void replaceTags(UUID personId, List<UUID> tagIds) {
        jdbc.sql("delete from person_tag where person_id = :personId")
                .param("personId", personId)
                .update();
        for (UUID tagId : tagIds) {
            jdbc.sql("insert into person_tag (person_id, tag_id) values (:personId, :tagId)")
                    .param("personId", personId)
                    .param("tagId", tagId)
                    .update();
        }
    }

    /**
     * Löscht die Person; ihre Zuweisungen und Tags verschwinden über die Löschregel der Datenbank mit. {@code false}, wenn es
     * sie in diesem Konto nicht gibt.
     */
    boolean delete(UUID accountId, UUID id) {
        int rows = jdbc.sql("delete from person where account_id = :accountId and id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .update();
        return rows == 1;
    }

    private static Map<String, Object> columns(PersonData data) {
        Birthday birthday = data.birthday();
        Map<String, Object> columns = new HashMap<>();
        columns.put("name", data.name());
        columns.put("relation", data.relation());
        columns.put("birthDay", birthday == null ? null : birthday.day());
        columns.put("birthMonth", birthday == null ? null : birthday.month());
        columns.put("birthYear", birthday == null ? null : birthday.year());
        columns.put("note", data.note());
        return columns;
    }

    private static Row row(ResultSet row) throws SQLException {
        Integer day = row.getObject("birth_day", Integer.class);
        Birthday birthday = day == null
                ? null
                : new Birthday(
                        day, row.getObject("birth_month", Integer.class), row.getObject("birth_year", Integer.class));
        return new Row(
                row.getObject("id", UUID.class),
                row.getString("name"),
                row.getString("relation"),
                birthday,
                row.getString("note"));
    }
}
