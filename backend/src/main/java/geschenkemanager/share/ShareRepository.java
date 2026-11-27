// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Liest und schreibt Teilen-Links: Tabellen {@code share} (der Link), {@code share_person} (seine Personen) und
 * {@code share_item} (die kopierten Ideen).
 *
 * <p>Alles, was ein angemeldetes Konto auslöst, nennt das Konto (QZ-08). Nur die öffentliche Ansicht sucht ohne Konto,
 * und zwar über den Hash des Tokens.
 */
@Repository
class ShareRepository {

    /**
     * Eine kopierte Idee mit der Person, zu der sie im Link gehört.
     *
     * @param personId Person. Dient nur zum Gruppieren und verlässt den Server nicht
     * @param title Titel
     * @param url Link oder {@code null}
     * @param occasionName Name des Anlasses oder {@code null}
     * @param imageId Kennung der Bildkopie oder {@code null}. Eine eigene Kennung, nicht die des Bildes am Eintrag
     */
    record ItemRow(UUID personId, String title, String url, String occasionName, UUID imageId) {}

    private final JdbcClient jdbc;

    ShareRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- anlegen

    /**
     * Kennungen aller Personen des Kontos, zum Lesen gesperrt: Bis zum Ende der Transaktion kann keine davon gelöscht
     * werden, während ein Link mit ihr entsteht.
     */
    Set<UUID> lockPersons(UUID accountId) {
        return new HashSet<>(jdbc.sql("select id from person where account_id = :accountId order by id for share")
                .param("accountId", accountId)
                .query(UUID.class)
                .list());
    }

    /**
     * Sperrt alle Ideen des Kontos zum Lesen: Bis zum Ende der Transaktion kann keine davon geändert, umgewandelt oder
     * gelöscht werden. Der Snapshot enthält so genau den Stand, den die Transaktion gelesen hat.
     */
    void lockIdeas(UUID accountId) {
        jdbc.sql("select id from gift where account_id = :accountId and phase = 'IDEA' order by id for share")
                .param("accountId", accountId)
                .query(UUID.class)
                .list();
    }

    void insertShare(UUID id, UUID accountId, String tokenHash, OffsetDateTime createdAt) {
        jdbc.sql("""
                insert into share (id, account_id, token_hash, created_at)
                values (:id, :accountId, :tokenHash, :createdAt)
                """)
                .param("id", id)
                .param("accountId", accountId)
                .param("tokenHash", tokenHash)
                .param("createdAt", createdAt)
                .update();
    }

    void insertPerson(UUID shareId, UUID personId, int position) {
        jdbc.sql("insert into share_person (share_id, person_id, position) values (:shareId, :personId, :position)")
                .param("shareId", shareId)
                .param("personId", personId)
                .param("position", position)
                .update();
    }

    void insertItem(UUID shareId, UUID giftId, int position, ItemRow item) {
        jdbc.sql("""
                insert into share_item (share_id, person_id, gift_id, position, title, url, occasion_name, image_id)
                values (:shareId, :personId, :giftId, :position, :title, :url, :occasionName, :imageId)
                """)
                .param("shareId", shareId)
                .param("personId", item.personId())
                .param("giftId", giftId)
                .param("position", position)
                .param("title", item.title())
                .param("url", item.url())
                .param("occasionName", item.occasionName())
                .param("imageId", item.imageId())
                .update();
    }

    // ---------------------------------------------------------------- öffentliche Ansicht

    /**
     * Die kopierten Ideen des Links mit diesem Token-Hash: Personen in der gesendeten Reihenfolge, je Person die Ideen
     * in der gespeicherten Reihenfolge. Leer, wenn es den Link nicht (mehr) gibt.
     */
    List<ItemRow> findItems(String tokenHash) {
        return jdbc.sql("""
                select sp.person_id, si.title, si.url, si.occasion_name, si.image_id
                from share s
                join share_person sp on sp.share_id = s.id
                join share_item si on si.share_id = sp.share_id and si.person_id = sp.person_id
                where s.token_hash = :tokenHash
                order by sp.position, si.position
                """)
                .param("tokenHash", tokenHash)
                .query((row, number) -> new ItemRow(
                        row.getObject("person_id", UUID.class),
                        row.getString("title"),
                        row.getString("url"),
                        row.getString("occasion_name"),
                        row.getObject("image_id", UUID.class)))
                .list();
    }

    /**
     * Das Konto, dem der Link mit diesem Token-Hash gehört, wenn eine seiner kopierten Ideen genau diese Bildkopie
     * hat. Leer, wenn es den Link nicht gibt oder das Bild nicht zu ihm gehört: So lässt sich über ein Token kein Bild
     * eines anderen Links und kein Bild eines Eintrags abrufen.
     */
    Optional<UUID> findAccountOfImage(String tokenHash, UUID imageId) {
        return jdbc.sql("""
                select s.account_id
                from share s
                join share_item si on si.share_id = s.id
                where s.token_hash = :tokenHash and si.image_id = :imageId
                """)
                .param("tokenHash", tokenHash)
                .param("imageId", imageId)
                .query(UUID.class)
                .optional();
    }

    // ---------------------------------------------------------------- aufräumen

    /** Die Bildkopien aller Links des Kontos, in denen die Person vorkommt (auch die der anderen Personen darin). */
    List<UUID> imageIdsOfSharesWithPerson(UUID accountId, UUID personId) {
        return jdbc.sql("""
                select si.image_id
                from share_item si
                join share s on s.id = si.share_id
                where s.account_id = :accountId and si.image_id is not null
                  and s.id in (select share_id from share_person where person_id = :personId)
                """)
                .param("accountId", accountId)
                .param("personId", personId)
                .query(UUID.class)
                .list();
    }

    /** Die Bildkopien eines Eintrags in allen Links des Kontos. */
    List<UUID> imageIdsOfGift(UUID accountId, UUID giftId) {
        return jdbc.sql("""
                select si.image_id
                from share_item si
                join share s on s.id = si.share_id
                where s.account_id = :accountId and si.gift_id = :giftId and si.image_id is not null
                """)
                .param("accountId", accountId)
                .param("giftId", giftId)
                .query(UUID.class)
                .list();
    }

    /** Löscht jeden Link des Kontos, in dem die Person vorkommt, ganz (mit allen Personen und Ideen darin). */
    void deleteSharesWithPerson(UUID accountId, UUID personId) {
        jdbc.sql("""
                delete from share
                where account_id = :accountId
                  and id in (select share_id from share_person where person_id = :personId)
                """).param("accountId", accountId).param("personId", personId).update();
    }

    /**
     * Entfernt einen Eintrag aus allen Links des Kontos. Danach verschwinden Personen, die im Link keine Idee mehr
     * haben, und Links, die keine Person mehr haben.
     */
    void removeGift(UUID accountId, UUID giftId) {
        jdbc.sql("""
                delete from share_item si using share s
                where s.id = si.share_id and s.account_id = :accountId and si.gift_id = :giftId
                """).param("accountId", accountId).param("giftId", giftId).update();
        jdbc.sql("""
                delete from share_person sp using share s
                where s.id = sp.share_id and s.account_id = :accountId
                  and not exists (
                      select 1 from share_item si where si.share_id = sp.share_id and si.person_id = sp.person_id)
                """).param("accountId", accountId).update();
        jdbc.sql("""
                delete from share s
                where s.account_id = :accountId
                  and not exists (select 1 from share_person sp where sp.share_id = s.id)
                """).param("accountId", accountId).update();
    }
}
