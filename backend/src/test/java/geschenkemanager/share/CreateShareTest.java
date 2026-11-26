// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.OccasionBody;
import geschenkemanager.testsupport.PersonBody;
import geschenkemanager.testsupport.ShareApiTestBase;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Teilen-Link anlegen (E10.1, E10.2, ENT-10, QZ-10; Vertrag createShare): Snapshot aller Ideen der gewählten Personen
 * in der gesendeten Reihenfolge, Personen nur als „Person 1“, „Person 2“ …; Personen ohne Idee fallen weg, die Labels
 * bleiben lückenlos, die Ideen stehen je Person in der Reihenfolge von {@code GET /gifts} (Regel Backend). Das Token
 * wird nur als SHA-256-Hash gespeichert (Regel Backend).
 */
@IntegrationTest
@DisplayName("Teilen: Link anlegen")
class CreateShareTest extends ShareApiTestBase {

    @Test
    @DisplayName("E10.1, QZ-10: 201 mit path und createdAt; Ansicht nur mit Ideen (nicht Geschenke, nicht vergangene),"
            + " Personen in gesendeter Reihenfolge, Ideen wie GET /gifts sortiert, genau die Felder title, url,"
            + " imageUrl, occasionName; keine Namen, Beschreibungen, Notizen, Aufgaben, Kontonamen, Daten")
    void createsSnapshotOfIdeasOnly() {
        String max = createPerson(anna, PersonBody.create("Max", "Freund").note("Notiz-geheim"))
                .path("id")
                .asString();
        String eva = personWithoutBirthday(anna, "Eva");
        JsonNode book = createGift(
                anna,
                GiftBody.create(max, "Buch").description("Beschreibung-geheim").url("https://example.org/buch"));
        addTask(anna, id(book), "Aufgabe-geheim");
        createIdea(anna, max, "Kerze", christmasId(anna));
        inProgressGift(anna, max, "Rad", christmasId(anna));
        givenGift(anna, max, "Altes", "2026-11-01");
        createIdea(anna, eva, "Tee");

        ApiResponse response = createShare(anna, List.of(eva, max));

        assertThat(response.status()).as("%s", response).isEqualTo(201);
        JsonNode share = response.json();
        assertThat(share.propertyNames()).containsExactlyInAnyOrder("path", "createdAt");
        assertThat(OffsetDateTime.parse(share.path("createdAt").asString()).toInstant())
                .isEqualTo(clock.instant());

        ApiResponse view = publicShare(token(share));
        assertThat(view.status()).as("%s", view).isEqualTo(200);
        JsonNode body = view.json();
        assertThat(body.propertyNames()).containsExactly("persons");
        assertThat(labels(body)).containsExactly("Person 1", "Person 2");
        assertThat(titlesPerPerson(body)).containsExactly(List.of("Tee"), List.of("Kerze", "Buch"));
        for (JsonNode person : body.path("persons")) {
            assertThat(person.propertyNames()).containsExactlyInAnyOrder("label", "items");
            for (JsonNode item : person.path("items")) {
                assertThat(item.propertyNames()).containsExactlyInAnyOrder("title", "url", "imageUrl", "occasionName");
                assertNullField(item, "imageUrl");
            }
        }
        JsonNode candle = body.path("persons").get(1).path("items").get(0);
        assertThat(candle.path("occasionName").asString())
                .isEqualTo(occasion(anna, "CHRISTMAS").path("name").asString());
        assertNullField(candle, "url");
        JsonNode bookItem = body.path("persons").get(1).path("items").get(1);
        assertThat(bookItem.path("url").asString()).isEqualTo("https://example.org/buch");
        assertNullField(bookItem, "occasionName");
        assertThat(view.body())
                .doesNotContain(
                        "Max",
                        "Eva",
                        "Beschreibung-geheim",
                        "Notiz-geheim",
                        "Aufgabe-geheim",
                        DEFAULT_TASK,
                        "Rad",
                        "Altes",
                        "Anna",
                        "anna",
                        "2026",
                        max,
                        eva,
                        id(book));
    }

    @Test
    @DisplayName("ENT-10: Snapshot – spätere Änderungen (Titel, Link, Anlass umbenannt, neue Idee, Idee umgewandelt)"
            + " erscheinen im Link nicht")
    void snapshotDoesNotChange() {
        String max = personWithoutBirthday(anna, "Max");
        String wedding = createOccasion(anna, "Hochzeit", "2027-05-01", "ONCE");
        JsonNode book = createIdea(anna, max, "Buch", wedding);
        JsonNode candle = createIdea(anna, max, "Kerze");
        String token = share(anna, max);
        JsonNode before = publicShareOk(token);

        GiftBody changed = GiftBody.updateOf(book).title("Anderes Buch").url("https://example.org");
        ok(anna.put(giftPath(id(book)), changed.toMap()), "Titel ändern");
        ok(
                anna.put(
                        occasionPath(wedding),
                        OccasionBody.of("Feier", "2027-05-01", "ONCE").toMap()),
                "umbenennen");
        createIdea(anna, max, "Neu");
        ok(convert(anna, id(candle), christmasId(anna)), "umwandeln");

        assertThat(publicShareOk(token)).isEqualTo(before);
        assertThat(titlesPerPerson(before)).containsExactly(List.of("Buch", "Kerze"));
        assertThat(before.path("persons")
                        .get(0)
                        .path("items")
                        .get(0)
                        .path("occasionName")
                        .asString())
                .isEqualTo("Hochzeit");
    }

    @Test
    @DisplayName("Regel Backend: Person ohne Ideen fällt weg, Labels lückenlos („Person 1“ ist die zweite gewählte)")
    void personWithoutIdeasIsOmitted() {
        String otto = personWithoutBirthday(anna, "Otto");
        inProgressGift(anna, otto, "Rad", christmasId(anna));
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");

        JsonNode view = publicShareOk(share(anna, otto, max));

        assertThat(labels(view)).containsExactly("Person 1");
        assertThat(titlesPerPerson(view)).containsExactly(List.of("Buch"));
    }

    @Test
    @DisplayName("Vertrag createShare NOTHING_TO_SHARE: keine einzige Idee bei den Personen (nur Geschenk, vergangenes"
            + " Geschenk, nichts) → 409, kein Link gespeichert")
    void nothingToShare() {
        String otto = personWithoutBirthday(anna, "Otto");
        inProgressGift(anna, otto, "Rad", christmasId(anna));
        givenGift(anna, otto, "Altes", "2026-11-01");
        String nina = personWithoutBirthday(anna, "Nina");

        assertProblem(createShare(anna, List.of(otto, nina)), 409, "NOTHING_TO_SHARE");
        assertThat(rowsMentioning("share_person", otto)).isZero();
    }

    @Test
    @DisplayName("Vertrag createShare: leere Liste oder null → 400 REQUIRED an personIds")
    void emptyOrNullPersonIds() {
        createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertFieldError(createShare(anna, List.of()), "personIds", "REQUIRED");
        assertFieldError(createShare(anna, null), "personIds", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag createShare: doppelte Person → 400 DUPLICATE an personIds[1], auch wenn sie keine Ideen hat"
            + " (400 vor 409)")
    void duplicatePerson() {
        String nina = personWithoutBirthday(anna, "Nina");

        assertFieldError(createShare(anna, List.of(nina, nina)), "personIds[1]", "DUPLICATE");
    }

    @Test
    @DisplayName("QZ-08: unbekannte oder fremde Person → 400 UNKNOWN_REFERENCE an personIds[n]; Ideen von bert werden"
            + " nie geteilt")
    void unknownOrForeignPerson() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");
        String bertsPerson = personWithoutBirthday(bert, "Berts Max");
        createIdea(bert, bertsPerson, "Berts Idee");

        assertFieldError(createShare(anna, List.of(max, bertsPerson)), "personIds[1]", "UNKNOWN_REFERENCE");
        assertFieldError(createShare(anna, List.of(UUID.randomUUID().toString())), "personIds[0]", "UNKNOWN_REFERENCE");
        assertThat(rowsMentioning("share_person", bertsPerson)).isZero();
    }

    @Test
    @DisplayName("Regel Backend: Token nur als SHA-256-Hash gespeichert – das Token selbst steht in keiner Zeile von"
            + " share, der Hash (hex oder Base64) schon")
    void tokenStoredOnlyAsHash() throws NoSuchAlgorithmException {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");

        String token = share(anna, max);

        byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
        List<String> forms = List.of(
                HexFormat.of().formatHex(hash),
                Base64.getEncoder().encodeToString(hash),
                Base64.getUrlEncoder().withoutPadding().encodeToString(hash));
        assertThat(rowsMentioning("share", token)).as("Token im Klartext").isZero();
        assertThat(forms.stream()
                        .mapToLong(form -> rowsMentioning("share", form))
                        .sum())
                .as("Hash gespeichert (hex, Base64 oder Base64url)")
                .isPositive();
    }
}
