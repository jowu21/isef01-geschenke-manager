// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Liest und schreibt Konten in der Tabelle {@code account}. */
@Repository
public class AccountRepository {

    private static final RowMapper<Account> ROW = (row, number) -> new Account(
            row.getObject("id", UUID.class),
            row.getString("username"),
            row.getString("password_hash"),
            row.getString("display_name"),
            row.getBoolean("test_account"));

    private final JdbcClient jdbc;

    AccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Aktives Konto mit genau diesem Benutzernamen; Groß- und Kleinschreibung zählt. */
    public Optional<Account> findByUsername(String username) {
        return jdbc.sql("select * from account where username = :username and active")
                .param("username", username)
                .query(ROW)
                .optional();
    }

    /** Aktives Konto mit dieser Kennung. */
    public Optional<Account> findById(UUID id) {
        return jdbc.sql("select * from account where id = :id and active")
                .param("id", id)
                .query(ROW)
                .optional();
    }

    /** Kennungen aller Konten, ob aktiv oder gesperrt. Für den täglichen Lauf der Benachrichtigungen. */
    public List<UUID> findAllIds() {
        return jdbc.sql("select id from account order by username")
                .query(UUID.class)
                .list();
    }

    /** Konto mit diesem Benutzernamen, ob aktiv oder gesperrt; nur für den Abgleich beim Start. */
    Optional<Account> findAnyByUsername(String username) {
        return jdbc.sql("select * from account where username = :username")
                .param("username", username)
                .query(ROW)
                .optional();
    }

    /** Sperrt alle Konten; der Abgleich beim Start schaltet danach die aus den Einstellungen wieder frei. */
    void deactivateAll() {
        jdbc.sql("update account set active = false").update();
    }

    void insert(Account account) {
        jdbc.sql("""
                insert into account (id, username, password_hash, display_name, test_account, active)
                values (:id, :username, :passwordHash, :displayName, :testAccount, true)
                """)
                .param("id", account.id())
                .param("username", account.username())
                .param("passwordHash", account.passwordHash())
                .param("displayName", account.displayName())
                .param("testAccount", account.testAccount())
                .update();
    }

    void update(Account account) {
        jdbc.sql("""
                update account
                set password_hash = :passwordHash, display_name = :displayName, test_account = :testAccount,
                    active = true
                where id = :id
                """)
                .param("id", account.id())
                .param("passwordHash", account.passwordHash())
                .param("displayName", account.displayName())
                .param("testAccount", account.testAccount())
                .update();
    }

    /**
     * Löscht das Konto mit allem, was daran hängt (R.7, QZ-11): Personen, Zuweisungen, Anlässe, Einträge, Aufgaben,
     * Benachrichtigungen und Teilen-Links verschwinden über die Löschregeln der Datenbank mit ({@code on delete
     * cascade}).
     *
     * <p>Vorher werden Personen, Einträge und Anlässe des Kontos gesperrt, in derselben Reihenfolge wie bei jeder
     * anderen Änderung (Person, Eintrag, Anlass). Eine Anfrage aus einem zweiten Fenster, die gerade einen Eintrag
     * ändert, läuft so zuerst zu Ende, statt sich mit dem Löschen gegenseitig zu blockieren.
     */
    void delete(UUID id) {
        lock("select id from person where account_id = :id order by id for update", id);
        lock("select id from gift where account_id = :id order by id for update", id);
        lock("select id from occasion where account_id = :id order by id for update", id);
        jdbc.sql("delete from account where id = :id").param("id", id).update();
    }

    /** Führt eine Abfrage mit {@code for update} aus. Das Ergebnis wird nicht gebraucht, nur die Sperre. */
    private void lock(String sql, UUID accountId) {
        jdbc.sql(sql).param("id", accountId).query(UUID.class).list();
    }
}
