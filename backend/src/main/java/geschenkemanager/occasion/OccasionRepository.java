// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Liest und schreibt Anlässe (Tabelle {@code occasion}) und liest, wer ihnen zugewiesen ist. */
@Repository
public class OccasionRepository {

    private final JdbcClient jdbc;

    OccasionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Legt für ein Konto die festen Anlässe an, soweit sie noch fehlen. */
    public void createFixedOccasions(UUID accountId) {
        for (OccasionKind kind : OccasionKind.values()) {
            jdbc.sql("""
                    insert into occasion (id, account_id, kind) values (:id, :accountId, :kind)
                    on conflict (account_id, kind) do nothing
                    """)
                    .param("id", UUID.randomUUID())
                    .param("accountId", accountId)
                    .param("kind", kind.name())
                    .update();
        }
    }

    /** Die Anlässe eines Kontos in der Reihenfolge Geburtstag, Weihnachten. */
    public List<Occasion> findByAccount(UUID accountId) {
        return jdbc.sql("select id, kind from occasion where account_id = :accountId order by kind")
                .param("accountId", accountId)
                .query((row, number) ->
                        new Occasion(row.getObject("id", UUID.class), OccasionKind.valueOf(row.getString("kind"))))
                .list();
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
}
