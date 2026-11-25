// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Liest und schreibt Anlässe (Tabelle {@code occasion}) und ihre Zuweisungen zu Personen ({@code person_occasion}).
 *
 * <p>Jede Abfrage nennt das Konto: Ein Anlass eines anderen Kontos wird nicht gefunden, nicht geändert und nicht
 * gelöscht, auch wenn jemand seine Kennung kennt (QZ-08).
 */
@Repository
public class OccasionRepository {

    private final JdbcClient jdbc;

    OccasionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Legt für ein Konto die festen Anlässe an, soweit sie noch fehlen. */
    public void createFixedOccasions(UUID accountId) {
        for (OccasionKind kind : OccasionKind.values()) {
            if (!kind.isFixed()) {
                continue;
            }
            jdbc.sql("""
                    insert into occasion (id, account_id, kind) values (:id, :accountId, :kind)
                    on conflict (account_id, kind) where kind <> 'CUSTOM' do nothing
                    """)
                    .param("id", UUID.randomUUID())
                    .param("accountId", accountId)
                    .param("kind", kind.name())
                    .update();
        }
    }

    /** Alle Anlässe eines Kontos, feste und eigene, ohne bestimmte Reihenfolge. */
    public List<Occasion> findByAccount(UUID accountId) {
        return jdbc.sql("select * from occasion where account_id = :accountId")
                .param("accountId", accountId)
                .query((row, number) -> occasion(row))
                .list();
    }

    /**
     * Wie {@link #findByAccount}, aber bis zum Ende der Transaktion zum Lesen gesperrt: Beim Zuweisen einer Person
     * kann so keiner der Anlässe gleichzeitig gelöscht werden. Nur in schreibenden Transaktionen aufrufen.
     */
    public List<Occasion> lockByAccountShared(UUID accountId) {
        return jdbc.sql("select * from occasion where account_id = :accountId for share")
                .param("accountId", accountId)
                .query((row, number) -> occasion(row))
                .list();
    }

    /** Ein Anlass des Kontos; leer, wenn es ihn dort nicht gibt. */
    public Optional<Occasion> find(UUID accountId, UUID id) {
        return jdbc.sql("select * from occasion where account_id = :accountId and id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> occasion(row))
                .optional();
    }

    /**
     * Ein Anlass des Kontos, zum Lesen gesperrt bis zum Ende der Transaktion: Wer einen Eintrag auf ihn legt, sorgt so
     * dafür, dass er nicht gleichzeitig gelöscht wird.
     */
    public Optional<Occasion> lockShared(UUID accountId, UUID id) {
        return jdbc.sql("select * from occasion where account_id = :accountId and id = :id for share")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> occasion(row))
                .optional();
    }

    /** Ein Anlass des Kontos, zum Ändern gesperrt bis zum Ende der Transaktion (vor dem Löschen). */
    Optional<Occasion> lock(UUID accountId, UUID id) {
        return jdbc.sql("select * from occasion where account_id = :accountId and id = :id for update")
                .param("accountId", accountId)
                .param("id", id)
                .query((row, number) -> occasion(row))
                .optional();
    }

    /** Je Anlass des Kontos die zugewiesenen Personen; Anlässe ohne Personen fehlen. */
    public Map<UUID, List<UUID>> personIdsByOccasion(UUID accountId) {
        Map<UUID, List<UUID>> result = new HashMap<>();
        jdbc.sql("""
                select po.occasion_id, po.person_id
                from person_occasion po
                join occasion o on o.id = po.occasion_id
                join person p on p.id = po.person_id
                where o.account_id = :accountId
                order by p.name, p.id
                """).param("accountId", accountId).query(row -> {
            result.computeIfAbsent(row.getObject("occasion_id", UUID.class), id -> new ArrayList<>())
                    .add(row.getObject("person_id", UUID.class));
        });
        return result;
    }

    /**
     * Je Person des Kontos, ob sie einen Geburtstag hat; für die Zuweisung zum Anlass Geburtstag. Die Personen sind bis
     * zum Ende der Transaktion zum Lesen gesperrt, damit keine während der Zuweisung gelöscht wird.
     */
    Map<UUID, Boolean> lockPersonsWithBirthday(UUID accountId) {
        Map<UUID, Boolean> result = new HashMap<>();
        jdbc.sql("""
                select id, birth_day is not null as has_birthday from person where account_id = :accountId
                for share
                """).param("accountId", accountId).query(row -> {
            result.put(row.getObject("id", UUID.class), row.getBoolean("has_birthday"));
        });
        return result;
    }

    /** Legt einen eigenen Anlass an. */
    void insertCustom(UUID accountId, UUID id, String name, LocalDate date, Recurrence recurrence) {
        jdbc.sql("""
                insert into occasion (id, account_id, kind, name, date, recurrence)
                values (:id, :accountId, 'CUSTOM', :name, :date, :recurrence)
                """)
                .param("id", id)
                .param("accountId", accountId)
                .param("name", name)
                .param("date", date)
                .param("recurrence", recurrence.name())
                .update();
    }

    /** Ändert einen eigenen Anlass; {@code false}, wenn es ihn in diesem Konto (als eigenen) nicht gibt. */
    boolean updateCustom(UUID accountId, UUID id, String name, LocalDate date, Recurrence recurrence) {
        int rows = jdbc.sql("""
                update occasion set name = :name, date = :date, recurrence = :recurrence
                where account_id = :accountId and id = :id and kind = 'CUSTOM'
                """)
                .param("id", id)
                .param("accountId", accountId)
                .param("name", name)
                .param("date", date)
                .param("recurrence", recurrence.name())
                .update();
        return rows == 1;
    }

    /**
     * Löscht einen eigenen Anlass; die Zuweisungen verschwinden über die Löschregel der Datenbank mit. {@code false},
     * wenn es ihn in diesem Konto (als eigenen) nicht gibt.
     */
    boolean deleteCustom(UUID accountId, UUID id) {
        int rows = jdbc.sql("delete from occasion where account_id = :accountId and id = :id and kind = 'CUSTOM'")
                .param("accountId", accountId)
                .param("id", id)
                .update();
        return rows == 1;
    }

    /** Ersetzt die Personen, die dem Anlass zugewiesen sind, durch genau diese. */
    void replacePersons(UUID occasionId, List<UUID> personIds) {
        jdbc.sql("delete from person_occasion where occasion_id = :occasionId")
                .param("occasionId", occasionId)
                .update();
        for (UUID personId : personIds) {
            jdbc.sql("insert into person_occasion (person_id, occasion_id) values (:personId, :occasionId)")
                    .param("personId", personId)
                    .param("occasionId", occasionId)
                    .update();
        }
    }

    private static Occasion occasion(ResultSet row) throws SQLException {
        return Occasion.fromColumns(
                row.getObject("id", UUID.class),
                row.getString("kind"),
                row.getString("name"),
                row.getObject("date", LocalDate.class),
                row.getString("recurrence"));
    }
}
