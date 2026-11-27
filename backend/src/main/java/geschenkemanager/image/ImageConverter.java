// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Wandelt ein hochgeladenes Bild in WebP um (ENT-06): die längste Seite höchstens {@value #MAX_SIDE} Pixel, Qualität
 * {@value #QUALITY}, ohne Metadaten (kein EXIF, kein GPS, kein XMP), gedreht nach der Ausrichtung aus EXIF.
 *
 * <p>Die Arbeit macht das Programm {@code vips} (libvips, für HEIC mit libheif), denn reines Java kann weder HEIC lesen
 * noch WebP schreiben. Es läuft als eigener Prozess mit Zeitgrenze: Stürzt es an einer kaputten Datei ab oder braucht
 * es zu lange, trifft das nur diesen einen Aufruf und nicht die Anwendung.
 *
 * <p>Drei Schritte:
 *
 * <ol>
 *   <li>{@code vipsheader} liest nur den Kopf der Datei: welcher Leser zuständig ist, Breite und Höhe. Mehr als
 *       {@value #MAX_PIXELS} Pixel → 413. So wird ein Bild, das als Datei klein ist, aber entpackt riesig wäre, gar
 *       nicht erst entpackt.
 *   <li>{@code vips <leser> upload dekodiert.tif}: Der Leser wird ausdrücklich genannt ({@link ImageFormat#loader()}),
 *       passend zum Format, das die Anwendung an den ersten Bytes erkannt hat. libvips sucht ihn nicht selbst aus. Das
 *       Ergebnis ist eine unkomprimierte Zwischendatei. Sie kann groß werden: gemessen bis etwa 400 MB (PNG mit 50
 *       Megapixeln, 16 Bit je Farbe und Transparenz), bei einem Foto vom Handy mit 12 Megapixeln 36 MB. Eine
 *       abgeschnittene oder kaputte Datei fällt hier auf → 415.
 *   <li>{@code vips thumbnail dekodiert.tif bild.webp}: verkleinert (nie vergrößert), dreht und schreibt WebP ohne
 *       Metadaten. Dieser Aufruf liest nur noch die eigene Zwischendatei.
 * </ol>
 *
 * <p>Jeder Aufruf läuft mit {@code VIPS_BLOCK_UNTRUSTED=1}: libvips schaltet damit alle Leser ab, die nicht für Dateien
 * aus fremder Quelle gedacht sind. {@code VIPS_CONCURRENCY=1} lässt jeden Aufruf nur auf einem Prozessorkern rechnen.
 * Zusammen mit der Grenze von zwei gleichzeitigen Umwandlungen ({@link ImageService}) bleibt die Last am Server so
 * berechenbar.
 */
@Component
public class ImageConverter {

    /** Name, unter dem die hochgeladene Datei im Arbeitsordner liegen muss. */
    public static final String UPLOAD = "upload";

    /** Größte Zahl an Pixeln (Breite mal Höhe), etwa 50 Megapixel; ein Foto vom Handy hat 12 bis 48. */
    static final long MAX_PIXELS = 50_000_000;

    /**
     * Größte Länge der längeren Seite des gespeicherten Bildes in Pixeln, egal ob Quer- oder Hochformat: Ein Foto mit
     * 4000 × 3000 wird 1600 × 1200, eines mit 3000 × 4000 wird 1200 × 1600. Kleinere Bilder bleiben, wie sie sind.
     */
    static final int MAX_SIDE = 1600;

    /** Qualität des WebP von 1 bis 100 (ENT-06: ca. 80 %). */
    static final int QUALITY = 80;

    /** So lange darf ein Aufruf von vips höchstens dauern. */
    static final Duration TIMEOUT = Duration.ofSeconds(30);

    private static final Logger LOG = LoggerFactory.getLogger(ImageConverter.class);

    /**
     * Wandelt die hochgeladene Datei um und gibt das fertige WebP zurück; es liegt im Arbeitsordner.
     *
     * @param workDir Arbeitsordner; darin liegt die hochgeladene Datei unter dem Namen {@link #UPLOAD}, hier entstehen
     *     die Zwischendateien. Der Aufrufer löscht ihn danach
     * @param format das Format, das an den ersten Bytes erkannt wurde
     * @throws ApiException 413 {@code FILE_TOO_LARGE} bei zu vielen Pixeln, 415 {@code UNSUPPORTED_IMAGE}, wenn sich
     *     die Datei nicht als Bild dieses Formats lesen lässt
     */
    public Path toWebp(Path workDir, ImageFormat format) {
        // Alle Dateinamen ohne Ordner: Die Aufrufe laufen im Arbeitsordner. So kann kein Zeichen aus dem Pfad des
        // Bildverzeichnisses von vips als Option gelesen werden.
        checkHeader(format, workDir);

        Result decoded = run(
                workDir,
                "vips",
                format.loader(),
                UPLOAD,
                "dekodiert.tif",
                "--fail-on",
                "truncated",
                "--access",
                "sequential");
        if (!decoded.ok()) {
            LOG.warn("Bild abgelehnt, {} kann es nicht lesen: {}", format.loader(), decoded.message());
            throw ApiException.of(ProblemCode.UNSUPPORTED_IMAGE);
        }

        // Hinter dem Namen der Zieldatei stehen die Optionen für das Schreiben in eckigen Klammern.
        // Die Zahl nach der Zieldatei ist die größte Breite, "--height" die größte Höhe; das Seitenverhältnis bleibt.
        // "--size down": nur verkleinern. Gedreht wird nach der Ausrichtung, die der Leser aus EXIF übernommen hat.
        Result written = run(
                workDir,
                "vips",
                "thumbnail",
                "dekodiert.tif",
                "bild.webp[Q=" + QUALITY + ",keep=none]",
                String.valueOf(MAX_SIDE),
                "--height",
                String.valueOf(MAX_SIDE),
                "--size",
                "down");
        if (!written.ok()) {
            // Das Bild ließ sich lesen. Scheitert das Schreiben, liegt es nicht an der Datei des Benutzers.
            throw new IllegalStateException("vips thumbnail fehlgeschlagen: " + written.message());
        }
        return workDir.resolve("bild.webp");
    }

    /** Schritt 1: Kopf lesen. Der Leser muss zum erkannten Format passen, die Zahl der Pixel unter der Grenze liegen. */
    private static void checkHeader(ImageFormat format, Path workDir) {
        String loader = header("vips-loader", workDir);
        if (!loader.equals(format.loader())) {
            LOG.warn("Bild abgelehnt: erkannt als {}, vips nennt den Leser {}", format, loader);
            throw ApiException.of(ProblemCode.UNSUPPORTED_IMAGE);
        }
        long width = Long.parseLong(header("width", workDir));
        long height = Long.parseLong(header("height", workDir));
        if (width * height > MAX_PIXELS) {
            throw ApiException.of(ProblemCode.FILE_TOO_LARGE);
        }
    }

    /** Ein Feld aus dem Kopf der Datei, z. B. {@code width}; 415, wenn vips den Kopf nicht lesen kann. */
    private static String header(String field, Path workDir) {
        Result result = run(workDir, "vipsheader", "-f", field, UPLOAD);
        if (!result.ok()) {
            LOG.warn("Bild abgelehnt, Kopf nicht lesbar: {}", result.message());
            throw ApiException.of(ProblemCode.UNSUPPORTED_IMAGE);
        }
        return result.output();
    }

    /**
     * Ergebnis eines Aufrufs.
     *
     * @param ok beendet mit Rückgabewert 0 innerhalb der Zeitgrenze
     * @param output was das Programm ausgegeben hat, ohne Leerraum am Rand
     * @param message Fehlermeldung des Programms für das Protokoll, gekürzt und in einer Zeile
     */
    private record Result(boolean ok, String output, String message) {}

    /**
     * Startet das Programm im Arbeitsordner und wartet höchstens {@link #TIMEOUT}. Ausgabe und Fehlermeldungen gehen in
     * Dateien: Würde sie niemand abholen, bliebe ein Programm mit viel Ausgabe sonst stehen.
     */
    private static Result run(Path workDir, String... command) {
        Path output = workDir.resolve("ausgabe.txt");
        Path errors = workDir.resolve("fehler.txt");
        ProcessBuilder builder = new ProcessBuilder(List.of(command))
                .directory(workDir.toFile())
                .redirectOutput(output.toFile())
                .redirectError(errors.toFile());
        builder.environment().put("VIPS_BLOCK_UNTRUSTED", "1");
        builder.environment().put("VIPS_CONCURRENCY", "1");
        try {
            Process process = builder.start();
            if (!process.waitFor(TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                // Beenden und kurz warten, bis der Prozess wirklich weg ist: Solange er läuft, hält er Dateien im
                // Arbeitsordner offen, den der Aufrufer gleich löscht.
                process.destroyForcibly();
                if (!process.waitFor(5, TimeUnit.SECONDS)) {
                    LOG.error("{} ließ sich nach der Zeitgrenze nicht beenden", command[0]);
                }
                return new Result(false, "", "Zeitgrenze von " + TIMEOUT.toSeconds() + " s überschritten");
            }
            // ISO 8859-1 liest jedes Byte; Meldungen können Bytes aus der Datei enthalten, die kein UTF-8 sind
            String message = Files.readString(errors, StandardCharsets.ISO_8859_1)
                    .strip()
                    .replaceAll("\\s+", " ");
            return new Result(
                    process.exitValue() == 0,
                    Files.readString(output, StandardCharsets.ISO_8859_1).strip(),
                    message.substring(0, Math.min(message.length(), 300)));
        } catch (IOException e) {
            // z. B. vips ist nicht installiert (Entwicklungsrechner unter Windows)
            throw new IllegalStateException(command[0] + " lässt sich nicht ausführen", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(command[0] + " unterbrochen", e);
        }
    }
}
