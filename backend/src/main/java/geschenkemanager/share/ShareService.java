// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.FieldErrorCode;
import geschenkemanager.common.JsonInput;
import geschenkemanager.common.ProblemCode;
import geschenkemanager.common.WebConfiguration;
import geschenkemanager.gift.Gift;
import geschenkemanager.gift.GiftService;
import geschenkemanager.gift.GiftStatus;
import geschenkemanager.image.ImageStore;
import geschenkemanager.share.PublicShare.Item;
import geschenkemanager.share.PublicShare.PersonGroup;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Teilen-Links anlegen und ohne Anmeldung anzeigen (E10.1, E10.2, ENT-10).
 *
 * <p>Ein Link ist ein Snapshot: Beim Anlegen werden Titel, Link, Name des Anlasses und Bild aller Ideen der gewählten
 * Personen kopiert. Das Bild wird als eigene Datei mit eigener Kennung kopiert. Spätere Änderungen an den Ideen
 * erscheinen im Link nicht, auch nicht ein ersetztes oder entferntes Bild. Nur das Löschen wirkt nach
 * ({@link ShareReferences}).
 *
 * <p>Das Token ist der einzige Schlüssel zum Link. Es besteht aus 128 zufälligen Bit (22 Zeichen) und wird nur als
 * SHA-256-Hash gespeichert. Ein so langes zufälliges Token lässt sich nicht erraten, deshalb genügt ein einfacher,
 * schneller Hash ohne Salz (anders als bei Passwörtern).
 */
@Service
public class ShareService {

    /** Anfang von {@code Share.path}: die Seite der SPA, die den Link ohne Anmeldung zeigt. */
    static final String PAGE_PREFIX = "/geteilt/";

    /** Form des Tokens (Parameter {@code ShareToken} in {@code openapi.yaml}). */
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{22}");

    /** 16 Byte = 128 Bit. In Base64 ohne Füllzeichen sind das genau 22 Zeichen. */
    private static final int TOKEN_BYTES = 16;

    private static final Logger LOG = LoggerFactory.getLogger(ShareService.class);

    private final ShareRepository shares;
    private final GiftService gifts;
    private final ImageStore images;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    ShareService(ShareRepository shares, GiftService gifts, ImageStore images, Clock clock) {
        this.shares = shares;
        this.gifts = gifts;
        this.images = images;
        this.clock = clock;
    }

    /**
     * Legt einen Teilen-Link mit allen Ideen der genannten Personen an.
     *
     * <p>Geprüft wird zuerst die Eingabe (400): {@code personIds} fehlt oder ist leer → {@code REQUIRED}, dieselbe
     * Person zweimal → {@code DUPLICATE}, unbekannte oder fremde Person → {@code UNKNOWN_REFERENCE}. Hat keine der
     * Personen eine Idee, gibt es nichts zu teilen (409 {@code NOTHING_TO_SHARE}).
     *
     * <p>Personen ohne Idee werden weggelassen. Die übrigen behalten die gesendete Reihenfolge, ihre Ideen die
     * Reihenfolge von {@code GET /gifts}. Personen und Ideen sind währenddessen gesperrt (erst Personen, dann
     * Einträge, wie überall), damit nichts davon gleichzeitig gelöscht wird.
     */
    @Transactional
    public Share create(UUID accountId, JsonNode body) {
        JsonInput input = new JsonInput(body);
        Set<UUID> ownPersons = shares.lockPersons(accountId);
        input.require("personIds");
        List<UUID> personIds = input.uuids("personIds", ownPersons::contains);
        if (body.path("personIds").isArray() && body.path("personIds").isEmpty()) {
            // eine leere Liste nennt niemanden, wie ein fehlender Wert
            input.error("personIds", FieldErrorCode.REQUIRED);
        }
        input.throwIfAny();

        shares.lockIdeas(accountId);
        Map<UUID, List<Gift>> ideasByPerson = new LinkedHashMap<>();
        for (UUID personId : personIds) {
            ideasByPerson.put(personId, new ArrayList<>());
        }
        // Die Liste kommt schon in der Reihenfolge von GET /gifts. Die bleibt je Person erhalten.
        for (Gift gift : gifts.list(accountId, null)) {
            if (gift.status() == GiftStatus.IDEA && ideasByPerson.containsKey(gift.personId())) {
                ideasByPerson.get(gift.personId()).add(gift);
            }
        }
        ideasByPerson.values().removeIf(List::isEmpty);
        if (ideasByPerson.isEmpty()) {
            throw ApiException.of(ProblemCode.NOTHING_TO_SHARE);
        }

        String token = newToken();
        UUID shareId = UUID.randomUUID();
        OffsetDateTime createdAt = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        shares.insertShare(shareId, accountId, hash(token), createdAt);
        Map<UUID, UUID> imageIds = gifts.imageIds(accountId);
        int personPosition = 0;
        for (Map.Entry<UUID, List<Gift>> person : ideasByPerson.entrySet()) {
            shares.insertPerson(shareId, person.getKey(), personPosition++);
            int itemPosition = 0;
            for (Gift idea : person.getValue()) {
                ShareRepository.ItemRow copy = new ShareRepository.ItemRow(
                        person.getKey(),
                        idea.title(),
                        idea.url(),
                        idea.occasionName(),
                        copyImage(accountId, imageIds.get(idea.id())));
                shares.insertItem(shareId, idea.id(), itemPosition++, copy);
            }
        }
        return new Share(PAGE_PREFIX + token, createdAt);
    }

    /**
     * Kopiert das Bild einer Idee für den Link und gibt die Kennung der Kopie zurück; {@code null} ohne Bild.
     *
     * <p>Die Kopie ist eine eigene Datei: Wird das Bild an der Idee später ersetzt oder entfernt, zeigt der Link
     * weiter den Stand von jetzt. Scheitert das Anlegen des Links danach noch, wird die Kopie wieder gelöscht.
     */
    private UUID copyImage(UUID accountId, UUID imageId) {
        if (imageId == null) {
            return null;
        }
        UUID copyId = UUID.randomUUID();
        images.deleteOnRollback(accountId, copyId);
        try {
            images.copy(accountId, imageId, copyId);
        } catch (UncheckedIOException e) {
            // Die Datei fehlt oder lässt sich nicht lesen. Der Link entsteht trotzdem, diese Idee dann ohne Bild.
            LOG.error("Bild {} von Konto {} ließ sich nicht für den Teilen-Link kopieren", imageId, accountId, e);
            images.delete(accountId, copyId);
            return null;
        }
        return copyId;
    }

    /**
     * Die öffentliche Ansicht zu einem Token. 404, wenn das Token nicht die richtige Form hat oder es keinen Link
     * (mehr) dazu gibt. Beides ist von außen nicht zu unterscheiden.
     *
     * <p>Die Personen heißen „Person 1“, „Person 2“ … und werden bei jedem Abruf neu durchgezählt: Fällt eine Person
     * weg, weil ihre letzte Idee gelöscht wurde, bleiben die Nummern lückenlos.
     */
    @Transactional(readOnly = true)
    public PublicShare find(String token) {
        if (!TOKEN.matcher(token).matches()) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
        // Die Zeilen kommen nach Person sortiert. Die LinkedHashMap behält diese Reihenfolge.
        Map<UUID, List<Item>> itemsByPerson = new LinkedHashMap<>();
        for (ShareRepository.ItemRow row : shares.findItems(hash(token))) {
            itemsByPerson
                    .computeIfAbsent(row.personId(), id -> new ArrayList<>())
                    .add(new Item(row.title(), row.url(), imageUrl(token, row.imageId()), row.occasionName()));
        }
        if (itemsByPerson.isEmpty()) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
        List<PersonGroup> groups = new ArrayList<>();
        for (List<Item> items : itemsByPerson.values()) {
            groups.add(new PersonGroup("Person " + (groups.size() + 1), items));
        }
        return new PublicShare(groups);
    }

    /**
     * Die Datei einer Bildkopie des Links zu diesem Token. 404, wenn das Token nicht die richtige Form hat, es den
     * Link nicht (mehr) gibt oder das Bild nicht zu ihm gehört (Vertrag getPublicShareImage).
     */
    @Transactional(readOnly = true)
    public Path imageFile(String token, UUID imageId) {
        if (!TOKEN.matcher(token).matches()) {
            throw ApiException.of(ProblemCode.NOT_FOUND);
        }
        return shares.findAccountOfImage(hash(token), imageId)
                .flatMap(accountId -> images.find(accountId, imageId))
                .orElseThrow(() -> ApiException.of(ProblemCode.NOT_FOUND));
    }

    /** Adresse einer Bildkopie für die öffentliche Ansicht, direkt im Browser nutzbar; {@code null} ohne Bild. */
    private static String imageUrl(String token, UUID imageId) {
        return imageId == null ? null : WebConfiguration.API_PREFIX + "/public/shares/" + token + "/images/" + imageId;
    }

    /** Neues Token: 128 zufällige Bit als 22 Zeichen aus Buchstaben, Ziffern, {@code -} und {@code _}. */
    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 über die 22 Zeichen des Tokens, als 64 Hex-Zeichen in Kleinbuchstaben. */
    static String hash(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 gehört zu jeder Java-Laufzeit
            throw new IllegalStateException(e);
        }
    }
}
