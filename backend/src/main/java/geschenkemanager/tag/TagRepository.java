// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.tag;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Liest die Tags (Tabelle {@code tag}). Sie gehören keinem Konto, deshalb nennt hier keine Abfrage ein Konto. Welche
 * Tags eine Person oder ein Eintrag trägt, lesen und schreiben die Repositorys für Personen und Einträge.
 */
@Repository
public class TagRepository {

    private final JdbcClient jdbc;

    TagRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Alle Tags in fester Reihenfolge (Spalte {@code position}): Kochen, Lesen, Sport, Technik, Musik. */
    public List<Tag> findAll() {
        return jdbc.sql("select id, name, tag_group from tag order by position")
                .query((row, number) ->
                        new Tag(row.getObject("id", UUID.class), row.getString("name"), row.getString("tag_group")))
                .list();
    }

    /** Die Kennungen aller Tags, um {@code tagIds} aus einer Eingabe zu prüfen. */
    public Set<UUID> findAllIds() {
        return findAll().stream().map(Tag::id).collect(Collectors.toSet());
    }
}
