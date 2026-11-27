// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * <p>Höchstens {@value #MAX_PARALLEL} Bilder werden gleichzeitig umgewandelt. Jede Umwandlung braucht Rechenzeit,
 * Arbeitsspeicher und für Sekunden eine große Zwischendatei; viele auf einmal würden den kleinen Server überlasten.
 * Weitere Uploads warten in der Reihenfolge ihres Eintreffens auf einen freien Platz.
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

    /** So viele Umwandlungen laufen höchstens gleichzeitig. */
    static final int MAX_PARALLEL = 2;

    /** So lange wartet ein Upload höchstens auf einen freien Platz. */
    static final Duration MAX_WAIT = Duration.ofSeconds(30);

    private static final Logger LOG = LoggerFactory.getLogger(ImageService.class);

    /**
     * Die Plätze für Umwandlungen. Wer umwandeln will, nimmt sich einen Platz und gibt ihn danach zurück. „Fair“
     * ({@code true}) heißt: Wer zuerst wartet, kommt zuerst dran.
     */
    private final Semaphore slots = new Semaphore(MAX_PARALLEL, true);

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
     * <p>Ist nach {@link #MAX_WAIT} noch kein Platz für die Umwandlung frei, endet der Aufruf mit 500
     * {@code INTERNAL_ERROR}. Der Vertrag kennt für „Server gerade überlastet“ keinen eigenen Code (ein 503 gibt es
     * dort nicht); mit dem Bild ist dann nichts falsch, deshalb passen 413 und 415 nicht.
     *
     * @return die Kennung des neuen Bildes
     * @throws ApiException 413 oder 415, wenn die Datei abgelehnt wird
     */
    public UUID store(UUID accountId, MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.of(ProblemCode.FILE_TOO_LARGE);
        }
        ImageFormat format;
        try {
            format = ImageFormat.detect(firstBytes(file))
                    .orElseThrow(() -> ApiException.of(ProblemCode.UNSUPPORTED_IMAGE));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        waitForSlot();
        try {
            return convertAndSave(accountId, file, format);
        } finally {
            slots.release();
        }
    }

    /** Wartet auf einen freien Platz für die Umwandlung, höchstens {@link #MAX_WAIT}. */
    private void waitForSlot() {
        try {
            if (!slots.tryAcquire(MAX_WAIT.toSeconds(), TimeUnit.SECONDS)) {
                LOG.warn("Bild nicht angenommen: nach {} s kein Platz für die Umwandlung frei", MAX_WAIT.toSeconds());
                throw ApiException.of(ProblemCode.INTERNAL_ERROR);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Warten auf die Umwandlung unterbrochen", e);
        }
    }

    private UUID convertAndSave(UUID accountId, MultipartFile file, ImageFormat format) {
        Path workDir = store.newWorkDir();
        try {
            file.transferTo(workDir.resolve(ImageConverter.UPLOAD));
            Path webp = converter.toWebp(workDir, format);
            UUID imageId = UUID.randomUUID();
            store.save(accountId, imageId, webp);
            return imageId;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            store.deleteWorkDir(workDir);
        }
    }

    /** Der Anfang der Datei, an dem das Format zu erkennen ist. */
    private static byte[] firstBytes(MultipartFile file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(ImageFormat.HEADER_BYTES);
        }
    }
}
