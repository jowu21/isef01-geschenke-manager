// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Liest und schreibt Benachrichtigungen (Tabelle {@code notification}). Jede Abfrage nennt das Konto (QZ-08).
 *
 * <p>Gespeichert ist nur, dass es eine Meldung gibt und ob sie gelesen ist. Den Inhalt berechnet der
 * {@link NotificationService} bei jedem Abruf.
 */
@Repository
class NotificationRepository {

    /**
     * Eine gespeicherte Meldung.
     *
     * @param id Kennung
     * @param type Art
     * @param personId Person, nur beim Geburtstag
     * @param occasionDate Termin
     * @param issuedOn Tag des Entstehens bzw. Stichtag
     * @param read ob gelesen
     */
    record Row(
            UUID id, NotificationType type, UUID personId, LocalDate occasionDate, LocalDate issuedOn, boolean read) {}

    private final JdbcClient jdbc;

    NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Sperrt die Personen des Kontos gegen Löschen, bis die Transaktion endet ({@code for key share}). Ändern lassen
     * sie sich weiter. Ohne diese Sperre könnten sich der Abgleich und das gleichzeitige Löschen einer Person
     * gegenseitig blockieren, oder eine Meldung würde für eine eben gelöschte Person angelegt. Immer in derselben
     * Reihenfolge (nach Kennung), damit sich zwei Läufe nicht überkreuzen.
     */
    void lockPersons(UUID accountId) {
        jdbc.sql("select id from person where account_id = :accountId order by id for key share")
                .param("accountId", accountId)
                .query(UUID.class)
                .list();
    }

    /** Alle gespeicherten Meldungen des Kontos, ohne bestimmte Reihenfolge. */
    List<Row> findAll(UUID accountId) {
        return jdbc.sql("select * from notification where account_id = :accountId")
                .param("accountId", accountId)
                .query((row, number) -> new Row(
                        row.getObject("id", UUID.class),
                        NotificationType.valueOf(row.getString("type")),
                        row.getObject("person_id", UUID.class),
                        row.getObject("occasion_date", LocalDate.class),
                        row.getObject("issued_on", LocalDate.class),
                        row.getBoolean("is_read")))
                .list();
    }

    /**
     * Legt eine ungelesene Meldung an. Gibt es sie schon (gleiche Person und gleicher Termin beim Geburtstag, gleicher
     * Termin und Stichtag bei Weihnachten), passiert nichts: Die Unique-Indizes der Tabelle erkennen das, auch wenn
     * zwei Läufe gleichzeitig einfügen.
     */
    void insertIfAbsent(
            UUID accountId, NotificationType type, UUID personId, LocalDate occasionDate, LocalDate issuedOn) {
        jdbc.sql("""
                insert into notification (id, account_id, type, person_id, occasion_date, issued_on, is_read)
                values (:id, :accountId, :type, :personId, :occasionDate, :issuedOn, false)
                on conflict do nothing
                """)
                .param("id", UUID.randomUUID())
                .param("accountId", accountId)
                .param("type", type.name())
                .param("personId", personId)
                .param("occasionDate", occasionDate)
                .param("issuedOn", issuedOn)
                .update();
    }

    /** Löscht eine Meldung des Kontos. */
    void delete(UUID accountId, UUID id) {
        jdbc.sql("delete from notification where account_id = :accountId and id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .update();
    }

    /** Markiert eine Meldung des Kontos als gelesen. {@code false}, wenn es sie dort nicht gibt. */
    boolean markRead(UUID accountId, UUID id) {
        int rows = jdbc.sql("update notification set is_read = true where account_id = :accountId and id = :id")
                .param("accountId", accountId)
                .param("id", id)
                .update();
        return rows == 1;
    }
}
