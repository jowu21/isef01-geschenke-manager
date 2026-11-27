// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Nimmt ein hochgeladenes Bild an (E8.2, ENT-06): prüfen, in WebP umwandeln, ablegen.
 *
 * <p>Geprüft wird in dieser Reihenfolge, das Billige zuerst:
 *
 * <ol>
 *   <li>Größe der Datei: mehr als 15 MB → 413 {@code FILE_TOO_LARGE}. Genau 15 MB sind erlaubt.
 *   <li>Format an den ersten Bytes ({@link ImageFormat}): kein JPEG, PNG, WebP oder HEIC → 415
 *       {@code UNSUPPORTED_IMAGE}.
 *   <li>Erst dann die Umwandlung ({@link ImageConverter}); sie lehnt Bilder mit zu vielen Pixeln (413) und kaputte
 *       Dateien (415) ab.
 * </ol>
 *
 * <p>Diese Klasse kennt keine Einträge. Wem das Bild gehört, trägt der Aufrufer danach in die Datenbank ein.
 */
@Service
public class ImageService {

    /**
     * Größte erlaubte Datei: 15 MB, gerechnet als 15 × 1024 × 1024 Byte. Gemessen wird die Datei selbst, nicht die
     * ganze Anfrage (die ist um den Rahmen des Formulars etwas größer, siehe {@code RequestSizeFilter}).
     */
    public static final long MAX_BYTES = 15L * 1024 * 1024;

    private final ImageConverter converter;
    private final ImageStore store;

    ImageService(ImageConverter converter, ImageStore store) {
        this.converter = converter;
        this.store = store;
    }

    /**
     * Prüft die Datei, wandelt sie um und legt das WebP in der Ablage des Kontos ab.
     *
     * <p>Umgewandelt wird in einem Arbeitsordner. Erst das fertige Bild kommt in die Ablage. Scheitert die Umwandlung,
     * bleibt dort deshalb nichts liegen, auch keine leere Datei.
     *
     * @return die Kennung des neuen Bildes
     * @throws ApiException 413 oder 415, wenn die Datei abgelehnt wird
     */
    public UUID store(UUID accountId, MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.of(ProblemCode.FILE_TOO_LARGE);
        }
        Path workDir = null;
        try {
            ImageFormat format = ImageFormat.detect(firstBytes(file))
                    .orElseThrow(() -> ApiException.of(ProblemCode.UNSUPPORTED_IMAGE));
            workDir = store.newWorkDir();
            file.transferTo(workDir.resolve(ImageConverter.UPLOAD));
            Path webp = converter.toWebp(workDir, format);
            UUID imageId = UUID.randomUUID();
            store.save(accountId, imageId, webp);
            return imageId;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            if (workDir != null) {
                store.deleteWorkDir(workDir);
            }
        }
    }

    /** Der Anfang der Datei, an dem das Format zu erkennen ist. */
    private static byte[] firstBytes(MultipartFile file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(ImageFormat.HEADER_BYTES);
        }
    }
}
