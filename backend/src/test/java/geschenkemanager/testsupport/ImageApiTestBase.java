// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

/**
 * Grundlage der Tests für Bilder (E8.2, ENT-06, Vertrag {@code putGiftImage}, {@code getGiftImage},
 * {@code deleteGiftImage}, {@code getPublicShareImage}): wie {@link ShareApiTestBase}, dazu Hochladen, Abrufen und der
 * Blick in das Verzeichnis der Bilddateien.
 *
 * <p><b>Umwandlung:</b> Die Anwendung wandelt jedes Bild mit dem Programm {@code vips} (libvips mit libheif) in WebP
 * um. Am Entwicklungsrechner unter Windows gibt es {@code vips} nicht. Tests, die eine echte Umwandlung brauchen
 * (jeder erfolgreiche Upload), rufen deshalb zuerst {@link #assumeConversionAvailable()} auf: in der CI ({@code CI}
 * gesetzt) laufen sie immer, sonst nur, wenn {@code vips} installiert ist (wie {@code HeicConversionTest}). Tests, die
 * vor der Umwandlung enden (Größe, Format laut Magic Bytes, fehlender Teil, 404), laufen überall.
 *
 * <p><b>Dateien:</b> Die Bilder liegen in {@code geschenke.images.dir} (in den Tests {@code target/test-bilder}). Die
 * Tests suchen eine Datei über ihre {@code imageId} irgendwo darunter (Name beginnt mit der ID, z. B.
 * {@code {accountId}/{imageId}.webp}); die genaue Ablage bleibt der Umsetzung überlassen.
 */
public abstract class ImageApiTestBase extends ShareApiTestBase {

    /** Eine UUID in Kleinbuchstaben, wie Java sie schreibt. */
    private static final String UUID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    /** {@code imageUrl} eines Eintrags: Adresse des Bildes mit {@code ?v={imageId}} gegen alte Bilder im Cache. */
    public static final Pattern GIFT_IMAGE_URL =
            Pattern.compile("^/api/v1/gifts/(" + UUID + ")/image\\?v=(" + UUID + ")$");

    /** {@code imageUrl} im Teilen-Link: {@code imageId} des Snapshots, wahlweise mit {@code ?v=}. */
    public static final Pattern PUBLIC_IMAGE_URL =
            Pattern.compile("^/api/v1/public/shares/([A-Za-z0-9_-]{22})/images/(" + UUID + ")(\\?v=" + UUID + ")?$");

    /** Größte Breite des gespeicherten WebP (ENT-06: ca. 1600 px). */
    public static final int MAX_WIDTH = 1600;

    private static Boolean conversionAvailable;

    @Value("${geschenke.images.dir}")
    private Path imagesDir;

    // ---------------------------------------------------------------- Umwandlung verfügbar?

    /** Überspringt den Test ohne {@code vips}, außer in der CI: Dort muss er laufen und schlägt sonst fehl. */
    protected static void assumeConversionAvailable() {
        assumeTrue(System.getenv("CI") != null || vipsInstalled(), "vips ist auf diesem Rechner nicht installiert");
    }

    private static synchronized boolean vipsInstalled() {
        if (conversionAvailable == null) {
            try {
                Process process = new ProcessBuilder("vips", "--version")
                        .redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start();
                conversionAvailable = process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
            } catch (IOException e) {
                conversionAvailable = false;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                conversionAvailable = false;
            }
        }
        return conversionAvailable;
    }

    // ---------------------------------------------------------------- Adressen und Aufrufe

    protected static String imagePath(String giftId) {
        return giftPath(giftId) + "/image";
    }

    protected static String publicImagePath(String token, String imageId) {
        return PUBLIC_SHARES + "/" + token + "/images/" + imageId;
    }

    /** {@code PUT /gifts/{id}/image} mit einer Datei. */
    protected static ApiResponse upload(ApiClient client, String giftId, byte[] content, String filename, String type) {
        return client.putFile(imagePath(giftId), filename, type, content);
    }

    /** Lädt ein JPEG 64 × 48 hoch; erwartet 200 und gibt den Eintrag zurück. */
    protected static JsonNode uploadJpeg(ApiClient client, String giftId) {
        return uploadOk(client, giftId, TestImages.jpeg(64, 48), "foto.jpg", "image/jpeg");
    }

    /** Hochladen; erwartet 200 mit dem ganzen Eintrag und einer {@code imageUrl} in der Form {@link #GIFT_IMAGE_URL}. */
    protected static JsonNode uploadOk(ApiClient client, String giftId, byte[] content, String filename, String type) {
        ApiResponse response = upload(client, giftId, content, filename, type);
        assertThat(response.status()).as("Bild hochladen: %s", response).isEqualTo(200);
        JsonNode gift = response.json();
        assertGiftSchema(gift);
        assertThat(id(gift)).isEqualTo(giftId);
        assertThat(gift.path("imageUrl").isString())
                .as("imageUrl gesetzt in %s", gift)
                .isTrue();
        return gift;
    }

    /** {@code imageId} aus der {@code imageUrl} eines Eintrags (Parameter {@code v}). */
    protected static String imageId(JsonNode gift) {
        Matcher matcher = GIFT_IMAGE_URL.matcher(gift.path("imageUrl").asString());
        assertThat(matcher.matches()).as("imageUrl in %s", gift).isTrue();
        assertThat(matcher.group(1)).as("Eintrag in imageUrl").isEqualTo(id(gift));
        return matcher.group(2);
    }

    /** {@code imageId} aus der {@code imageUrl} eines Eintrags im Teilen-Link; prüft auch das Token in der Adresse. */
    protected static String publicImageId(JsonNode item, String token) {
        Matcher matcher = PUBLIC_IMAGE_URL.matcher(item.path("imageUrl").asString());
        assertThat(matcher.matches()).as("imageUrl in %s", item).isTrue();
        assertThat(matcher.group(1)).as("Token in imageUrl").isEqualTo(token);
        return matcher.group(2);
    }

    /** Das Bild eines Eintrags (wie der Browser über {@code imageUrl}). */
    protected static BinaryResponse fetchImage(ApiClient client, JsonNode gift) {
        return client.getImage(gift.path("imageUrl").asString());
    }

    /** Öffentliches Bild von einem frischen Browser ohne Anmeldung. */
    protected BinaryResponse publicImage(String token, String imageId) {
        return new ApiClient(port).getImage(publicImagePath(token, imageId));
    }

    /** Erwartet 200 mit {@code Content-Type: image/webp} und einer WebP-Datei; gibt deren Kopf zurück. */
    protected static WebpInfo assertWebp(BinaryResponse response) {
        assertThat(response.status()).as("Bild abrufen: %s", response).isEqualTo(200);
        assertThat(response.header("Content-Type").orElse(""))
                .as("Content-Type")
                .startsWith("image/webp");
        assertThat(WebpInfo.isWebp(response.body())).as("RIFF/WEBP am Anfang").isTrue();
        return WebpInfo.of(response.body());
    }

    // ---------------------------------------------------------------- Dateien

    /** Dateien unter dem Bildverzeichnis, deren Name mit der {@code imageId} beginnt. */
    protected List<Path> storedFiles(String imageId) {
        if (!Files.isDirectory(imagesDir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(imagesDir)) {
            return files.filter(Files::isRegularFile)
                    .filter(f -> f.getFileName().toString().startsWith(imageId))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Genau eine Datei zu dieser {@code imageId}, als WebP. */
    protected void assertStored(String imageId) {
        List<Path> files = storedFiles(imageId);
        assertThat(files).as("Datei zu %s unter %s", imageId, imagesDir).hasSize(1);
        try {
            assertThat(WebpInfo.isWebp(Files.readAllBytes(files.getFirst())))
                    .as("gespeichert als WebP: %s", files.getFirst())
                    .isTrue();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Keine Datei mehr zu dieser {@code imageId} (gelöscht, bevor die Antwort kommt). */
    protected void assertNotStored(String imageId) {
        assertThat(storedFiles(imageId)).as("keine Datei mehr zu %s", imageId).isEmpty();
    }

    /** Alle Dateien unter dem Bildverzeichnis (für Vorher-nachher-Vergleiche). */
    protected List<Path> allStoredFiles() {
        if (!Files.isDirectory(imagesDir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(imagesDir)) {
            return files.filter(Files::isRegularFile).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
