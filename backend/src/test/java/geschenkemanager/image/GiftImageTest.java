// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.BinaryResponse;
import geschenkemanager.testsupport.ImageApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.TestImages;
import geschenkemanager.testsupport.WebpInfo;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Bild eines Eintrags ({@code PUT}, {@code GET}, {@code DELETE /gifts/{id}/image}; E8.2, ENT-06; Regeln Backend):
 * JPEG, PNG, WebP oder HEIC bis einschließlich 15 MiB, Format über die ersten Bytes (nicht Name oder Content-Type),
 * höchstens ca. 50 Megapixel; gespeichert und ausgeliefert als WebP ohne Metadaten, Drehung aus EXIF übernommen,
 * höchstens ca. 1600 px breit, nie vergrößert. {@code imageUrl} ist {@code /api/v1/gifts/{id}/image?v={imageId}}.
 *
 * <p>Tests mit erfolgreichem Upload brauchen {@code vips} ({@link #assumeConversionAvailable()}): in der CI immer,
 * unter Windows übersprungen. Größe, Magic Bytes, fehlender Teil und 404 entscheidet die Anwendung vor der Umwandlung;
 * diese Tests laufen überall. Nicht erneut geprüft (zentral): 401, 403 ohne CSRF-Token, keine UUID im Pfad.
 */
@IntegrationTest
@DisplayName("Bilder: hochladen, abrufen, entfernen")
class GiftImageTest extends ImageApiTestBase {

    // ---------------------------------------------------------------- Randfälle ohne Umwandlung

    @Test
    @DisplayName("Regel Backend: 15 MiB + 1 Byte → 413 FILE_TOO_LARGE, Eintrag ohne Bild")
    void oneByteTooLarge() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        ApiResponse response =
                upload(anna, id(idea), TestImages.jpegOfSize(TestImages.MAX_BYTES + 1), "foto.jpg", "image/jpeg");

        assertProblem(response, 413, "FILE_TOO_LARGE");
        assertNullField(getGift(anna, id(idea)), "imageUrl");
    }

    @Test
    @DisplayName("Regel Backend: genau 15 MiB sind erlaubt – eine Textdatei dieser Größe scheitert erst am Format"
            + " (415, nicht 413)")
    void exactlyFifteenMibPassesSizeLimit() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        ApiResponse response = upload(anna, id(idea), TestImages.text(TestImages.MAX_BYTES), "foto.jpg", "image/jpeg");

        assertProblem(response, 415, "UNSUPPORTED_IMAGE");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "GIF, bild.gif, image/gif",
        "Textdatei als JPEG benannt, foto.jpg, image/jpeg",
        "leere Datei, foto.png, image/png"
    })
    @DisplayName("Regel Backend (Magic Bytes): GIF, umbenannte Textdatei, leere Datei → 415 UNSUPPORTED_IMAGE,"
            + " Eintrag ohne Bild")
    void unsupportedFormat(String what, String filename, String contentType) {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        byte[] content = switch (what) {
            case "GIF" -> TestImages.gif(32, 32);
            case "leere Datei" -> new byte[0];
            default -> TestImages.text(200);
        };

        assertProblem(upload(anna, id(idea), content, filename, contentType), 415, "UNSUPPORTED_IMAGE");
        assertNullField(getGift(anna, id(idea)), "imageUrl");
    }

    @Test
    @DisplayName("Vertrag putGiftImage (file Pflicht): Teil heißt nicht „file“ → 400 REQUIRED an file")
    void missingFilePart() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        ApiResponse response =
                anna.putMultipart(imagePath(id(idea)), "bild", "foto.jpg", "image/jpeg", TestImages.jpeg(16, 16));

        assertFieldError(response, "file", "REQUIRED");
    }

    @Test
    @DisplayName("QZ-08, Regel Backend: Eintrag von bert oder unbekannt → 404 bei PUT, GET und DELETE; berts Eintrag"
            + " bleibt ohne Bild")
    void unknownOrForeignGift() {
        JsonNode berts = createIdea(bert, personWithoutBirthday(bert, "Bea"), "Buch");
        String unknown = UUID.randomUUID().toString();

        for (String giftId : new String[] {id(berts), unknown}) {
            assertProblem(upload(anna, giftId, TestImages.jpeg(16, 16), "foto.jpg", "image/jpeg"), 404, "NOT_FOUND");
            assertProblem(anna.getImage(imagePath(giftId)).asText(), 404, "NOT_FOUND");
            assertProblem(anna.delete(imagePath(giftId)), 404, "NOT_FOUND");
        }
        assertNullField(getGift(bert, id(berts)), "imageUrl");
    }

    @Test
    @DisplayName("Vertrag getGiftImage: Eintrag ohne Bild → GET 404; DELETE ohne Bild → 200 mit dem Eintrag, imageUrl"
            + " null (Annahme: wiederholbar)")
    void giftWithoutImage() {
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        assertProblem(anna.getImage(imagePath(id(idea))).asText(), 404, "NOT_FOUND");
        JsonNode after = ok(anna.delete(imagePath(id(idea))), "Bild entfernen ohne Bild");
        assertNullField(after, "imageUrl");
        assertGiftSchema(after);
    }

    // ---------------------------------------------------------------- Randfälle mit Umwandlung

    @Test
    @DisplayName("Regel Backend: genau 15 MiB (JPEG, hinten mit Nullen aufgefüllt) → 200")
    void exactlyFifteenMibJpeg() {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode gift = uploadOk(anna, id(idea), TestImages.jpegOfSize(TestImages.MAX_BYTES), "foto.jpg", "image/jpeg");

        assertWebp(fetchImage(anna, gift));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"abgeschnittenes JPEG, 415, UNSUPPORTED_IMAGE", "56 Megapixel, 413, FILE_TOO_LARGE"})
    @DisplayName("Regel Backend: JPEG nach der Hälfte abgeschnitten → 415 UNSUPPORTED_IMAGE (kein 500); PNG mit"
            + " 8000 × 7000 Pixeln (über ca. 50 MP, Vertrag putGiftImage) → 413 FILE_TOO_LARGE; Eintrag ohne Bild, keine Datei"
            + " angelegt")
    void brokenOrHugeImage(String what, int status, String code) {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        byte[] content;
        String filename;
        if (what.equals("abgeschnittenes JPEG")) {
            byte[] jpeg = TestImages.noisyJpeg(200, 150);
            content = TestImages.truncated(jpeg, jpeg.length / 2);
            filename = "foto.jpg";
        } else {
            content = TestImages.hugePng(8000, 7000);
            filename = "riesig.png";
        }
        int filesBefore = allStoredFiles().size();

        assertProblem(upload(anna, id(idea), content, filename, "application/octet-stream"), status, code);
        assertNullField(getGift(anna, id(idea)), "imageUrl");
        assertThat(allStoredFiles()).as("keine neue Datei").hasSize(filesBefore);
    }

    // ---------------------------------------------------------------- Normalverhalten

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "JPEG, foto.jpg, image/jpeg, 64, 48",
        "PNG mit Alpha, bild.png, image/png, 40, 30",
        "WebP, bild.webp, image/webp, 48, 32",
        "HEIC, IMG_0001.HEIC, image/heic, 64, 48"
    })
    @DisplayName("E8.2, ENT-06: JPEG, PNG, WebP, HEIC → 200 mit dem ganzen Eintrag, imageUrl …/image?v={imageId};"
            + " GET liefert image/webp in Originalgröße (kleine Bilder nicht vergrößert); eine Datei gespeichert;"
            + " GET /gifts/{id} mit derselben imageUrl")
    void eachFormatIsStoredAsWebp(String format, String filename, String contentType, int width, int height) {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        byte[] content = switch (format) {
            case "JPEG" -> TestImages.jpeg(64, 48);
            case "PNG mit Alpha" -> TestImages.pngWithAlpha(40, 30);
            case "WebP" -> TestImages.resource(TestImages.WEBP);
            default -> TestImages.resource(TestImages.HEIC);
        };

        JsonNode gift = uploadOk(anna, id(idea), content, filename, contentType);

        assertThat(gift.path("title").asString()).isEqualTo("Buch");
        assertThat(taskTexts(gift)).isEqualTo(taskTexts(idea));
        WebpInfo webp = assertWebp(fetchImage(anna, gift));
        assertThat(webp.width()).as("Breite").isEqualTo(width);
        assertThat(webp.height()).as("Höhe").isEqualTo(height);
        assertStored(imageId(gift));
        assertThat(getGift(anna, id(idea)).path("imageUrl").asString())
                .isEqualTo(gift.path("imageUrl").asString());
    }

    @Test
    @DisplayName("ENT-06 (ohne Metadaten): JPEG mit EXIF-Drehung, GPS, Kamera und XMP → WebP ohne EXIF- und"
            + " XMP-Abschnitt, ohne Reste davon; Drehung übernommen (64 × 32 gespeichert, 32 × 64 angezeigt)")
    void metadataIsRemovedAndRotationApplied() {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode gift =
                uploadOk(anna, id(idea), TestImages.resource(TestImages.JPEG_EXIF), "IMG_0002.JPG", "image/jpeg");

        BinaryResponse image = fetchImage(anna, gift);
        WebpInfo webp = assertWebp(image);
        assertThat(webp.chunks()).doesNotContain("EXIF", "XMP ");
        assertThat(TestImages.contains(image.body(), "Exif")).as("EXIF-Kennung").isFalse();
        assertThat(TestImages.contains(image.body(), TestImages.EXIF_MAKE))
                .as("Kamera")
                .isFalse();
        assertThat(TestImages.contains(image.body(), TestImages.XMP_MARKER))
                .as("XMP")
                .isFalse();
        assertThat(webp.width()).as("Breite nach Drehung").isEqualTo(32);
        assertThat(webp.height()).as("Höhe nach Drehung").isEqualTo(64);
    }

    @Test
    @DisplayName("ENT-06: PNG 3200 × 200 → höchstens 1600 px breit, Seitenverhältnis bleibt (16 : 1)")
    void wideImageIsScaledDown() {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode gift = uploadOk(anna, id(idea), TestImages.png(3200, 200), "breit.png", "image/png");

        WebpInfo webp = assertWebp(fetchImage(anna, gift));
        assertThat(webp.width()).isLessThanOrEqualTo(MAX_WIDTH).isGreaterThan(200);
        assertThat(Math.abs(webp.width() - 16 * webp.height()))
                .as("Seitenverhältnis von %d × %d", webp.width(), webp.height())
                .isLessThanOrEqualTo(16);
    }

    @Test
    @DisplayName("Regel Backend: PNG 200 × 3200 → längste Seite höchstens 1600 px, auch im Hochformat")
    void tallImageIsScaledDown() {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode gift = uploadOk(anna, id(idea), TestImages.png(200, 3200), "hoch.png", "image/png");

        WebpInfo webp = assertWebp(fetchImage(anna, gift));
        assertThat(webp.height()).isLessThanOrEqualTo(MAX_WIDTH).isGreaterThan(200);
        assertThat(Math.abs(webp.height() - 16 * webp.width()))
                .as("Seitenverhältnis von %d × %d", webp.width(), webp.height())
                .isLessThanOrEqualTo(16);
    }

    @Test
    @DisplayName("Regel Backend (Magic Bytes): ein PNG mit Namen foto.heic und Content-Type image/heic → 200")
    void formatComesFromContentNotName() {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");

        JsonNode gift = uploadOk(anna, id(idea), TestImages.png(20, 10), "foto.heic", "image/heic");

        WebpInfo webp = assertWebp(fetchImage(anna, gift));
        assertThat(webp.width()).isEqualTo(20);
    }

    @Test
    @DisplayName("E8.2, Regel Backend: Bild ersetzen → neue imageId in imageUrl (kein altes Bild aus dem Cache), GET"
            + " liefert das neue, die alte Datei ist weg; DELETE → 200 mit imageUrl null, GET 404, Datei weg")
    void replaceAndDelete() {
        assumeConversionAvailable();
        JsonNode idea = createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch");
        JsonNode first = uploadJpeg(anna, id(idea));
        String firstImage = imageId(first);

        JsonNode second = uploadOk(anna, id(idea), TestImages.png(30, 20), "neu.png", "image/png");

        String secondImage = imageId(second);
        assertThat(secondImage).isNotEqualTo(firstImage);
        assertThat(assertWebp(fetchImage(anna, second)).width()).isEqualTo(30);
        assertNotStored(firstImage);
        assertStored(secondImage);

        JsonNode deleted = ok(anna.delete(imagePath(id(idea))), "Bild entfernen");

        assertNullField(deleted, "imageUrl");
        assertGiftSchema(deleted);
        assertNullField(getGift(anna, id(idea)), "imageUrl");
        assertProblem(anna.getImage(imagePath(id(idea))).asText(), 404, "NOT_FOUND");
        assertNotStored(secondImage);
    }

    @Test
    @DisplayName("QZ-08: bert kann annas Bild nicht abrufen (404), auch nicht über annas imageUrl")
    void otherAccountCannotFetchImage() {
        assumeConversionAvailable();
        JsonNode gift = uploadJpeg(anna, id(createIdea(anna, personWithoutBirthday(anna, "Max"), "Buch")));

        assertProblem(fetchImage(bert, gift).asText(), 404, "NOT_FOUND");
    }
}
