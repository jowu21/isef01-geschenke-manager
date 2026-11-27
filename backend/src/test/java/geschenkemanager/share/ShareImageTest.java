// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.BinaryResponse;
import geschenkemanager.testsupport.ImageApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.TestImages;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Bilder im Teilen-Link (E10.2, QZ-10; Vertrag getPublicShareImage, createShare; Regeln Backend): {@code POST /shares}
 * kopiert das Bild jeder Idee als eigene Datei mit eigener {@code imageId}; {@code GET /public/shares/{token}/images/
 * {imageId}} liefert sie ohne Anmeldung, nur wenn die {@code imageId} zu diesem Token gehört, mit denselben Headern
 * und derselben Begrenzung wie die Ansicht. Die Kopie bleibt, wenn das Bild am Eintrag ersetzt oder entfernt wird, und
 * verschwindet mit dem Eintrag im Link bzw. mit dem Link.
 */
@IntegrationTest
@DisplayName("Teilen: Bilder")
class ShareImageTest extends ImageApiTestBase {

    // ---------------------------------------------------------------- Randfälle ohne Umwandlung

    @Test
    @DisplayName("Vertrag getPublicShareImage: unbekannte imageId, unbekanntes Token → 404 ohne Anmeldung (nicht 401),"
            + " mit no-store, no-referrer, noindex")
    void unknownImageIsNotFound() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");
        String token = share(anna, max);

        for (String path : new String[] {
            publicImagePath(token, UUID.randomUUID().toString()),
            publicImagePath("AAAAAAAAAAAAAAAAAAAAAA", UUID.randomUUID().toString())
        }) {
            ApiResponse response = new ApiClient(port).getImage(path).asText();
            assertProblem(response, 404, "NOT_FOUND");
            assertPrivacyHeaders(response);
        }
    }

    // ---------------------------------------------------------------- Normalverhalten

    @Test
    @DisplayName("E10.2, Regel Backend: Snapshot mit eigener Kopie – imageUrl /api/v1/public/shares/{token}/images/"
            + "{imageId} mit anderer imageId als am Eintrag, eigene Datei; ohne Anmeldung 200 image/webp mit den"
            + " Datenschutz-Headern und denselben Bytes; Idee ohne Bild → imageUrl null")
    void snapshotHasOwnImageCopy() {
        assumeConversionAvailable();
        String max = personWithoutBirthday(anna, "Max");
        JsonNode gift = uploadJpeg(anna, id(createIdea(anna, max, "Buch")));
        createIdea(anna, max, "Tee");
        byte[] original = fetchImage(anna, gift).body();

        String token = share(anna, max);

        JsonNode items = publicShareOk(token).path("persons").get(0).path("items");
        JsonNode withImage = itemTitled(items, "Buch");
        assertNullField(itemTitled(items, "Tee"), "imageUrl");
        String copy = publicImageId(withImage, token);
        assertThat(copy).as("eigene imageId im Link").isNotEqualTo(imageId(gift));
        assertStored(copy);
        assertStored(imageId(gift));

        BinaryResponse image =
                new ApiClient(port).getImage(withImage.path("imageUrl").asString());
        assertWebp(image);
        assertPrivacyHeaders(image.asText());
        assertThat(image.body()).as("gleicher Inhalt wie am Eintrag").isEqualTo(original);
    }

    @Test
    @DisplayName("Vertrag getPublicShareImage (imageId gegen Token geprüft): Bild aus Link A über Token B → 404; die"
            + " imageId des Eintrags selbst über das Token → 404")
    void imageIdMustBelongToToken() {
        assumeConversionAvailable();
        String max = personWithoutBirthday(anna, "Max");
        JsonNode gift = uploadJpeg(anna, id(createIdea(anna, max, "Buch")));
        String eva = personWithoutBirthday(anna, "Eva");
        uploadJpeg(anna, id(createIdea(anna, eva, "Tee")));
        String tokenA = share(anna, max);
        String tokenB = share(anna, eva);
        String copyA = publicImageId(onlyItem(publicShareOk(tokenA)), tokenA);

        assertThat(publicImage(tokenA, copyA).status()).isEqualTo(200);
        assertProblem(publicImage(tokenB, copyA).asText(), 404, "NOT_FOUND");
        assertProblem(publicImage(tokenA, imageId(gift)).asText(), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Regel Backend: Bild am Eintrag ersetzen und dann entfernen → Kopie im Link bleibt (200, gleiche"
            + " Bytes, Datei vorhanden), die Dateien am Eintrag sind weg")
    void copyOutlivesChangesAtGift() {
        assumeConversionAvailable();
        String max = personWithoutBirthday(anna, "Max");
        JsonNode first = uploadJpeg(anna, id(createIdea(anna, max, "Buch")));
        String token = share(anna, max);
        String copy = publicImageId(onlyItem(publicShareOk(token)), token);
        byte[] shared = publicImage(token, copy).body();

        JsonNode second = uploadOk(anna, id(first), TestImages.png(30, 20), "neu.png", "image/png");
        assertThat(anna.delete(imagePath(id(first))).status()).isEqualTo(200);

        BinaryResponse after = publicImage(token, copy);
        assertWebp(after);
        assertThat(after.body()).isEqualTo(shared);
        assertStored(copy);
        assertNotStored(imageId(first));
        assertNotStored(imageId(second));
    }

    @Test
    @DisplayName("Regel Backend: Eintrag löschen → aus dem Link entfernt, Kopie weg (Datei und 404); Person löschen →"
            + " Link weg, Kopien in jedem Link mit ihr weg")
    void copyIsRemovedWithItemOrLink() {
        assumeConversionAvailable();
        String max = personWithoutBirthday(anna, "Max");
        JsonNode book = uploadJpeg(anna, id(createIdea(anna, max, "Buch")));
        createIdea(anna, max, "Tee");
        String eva = personWithoutBirthday(anna, "Eva");
        JsonNode cup = uploadJpeg(anna, id(createIdea(anna, eva, "Tasse")));
        String tokenMax = share(anna, max);
        String tokenBoth = share(anna, max, eva);
        String bookCopy = publicImageId(itemTitled(itemsOf(publicShareOk(tokenMax), 0), "Buch"), tokenMax);
        String cupCopy = publicImageId(itemTitled(itemsOf(publicShareOk(tokenBoth), 1), "Tasse"), tokenBoth);

        assertThat(anna.delete(giftPath(id(book))).status()).isEqualTo(204);

        assertNotStored(imageId(book));
        assertNotStored(bookCopy);
        assertProblem(publicImage(tokenMax, bookCopy).asText(), 404, "NOT_FOUND");
        assertThat(publicImage(tokenBoth, cupCopy).status())
                .as("anderer Eintrag im Link")
                .isEqualTo(200);

        assertThat(anna.delete(PERSONS + "/" + eva).status()).isEqualTo(204);

        assertNotStored(imageId(cup));
        assertNotStored(cupCopy);
        assertProblem(publicShare(tokenBoth), 404, "NOT_FOUND");
    }

    private static JsonNode itemsOf(JsonNode publicShare, int person) {
        return publicShare.path("persons").get(person).path("items");
    }

    private static JsonNode onlyItem(JsonNode publicShare) {
        JsonNode items = itemsOf(publicShare, 0);
        assertThat(items).hasSize(1);
        return items.get(0);
    }

    private static JsonNode itemTitled(JsonNode items, String title) {
        for (JsonNode item : items) {
            if (item.path("title").asString().equals(title)) {
                return item;
            }
        }
        throw new AssertionError("kein Eintrag " + title + " in " + items);
    }
}
