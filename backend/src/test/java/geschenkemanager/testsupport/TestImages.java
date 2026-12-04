// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Testbilder für die Bild-Tests (Regel Backend: klein, selbst erzeugt, ohne Personen, Metadaten nur, wo ein Test das
 * Entfernen prüft).
 *
 * <p>JPEG, PNG und GIF entstehen hier zur Laufzeit mit {@link ImageIO} (ohne Metadaten), große Dateien ebenso, damit
 * sie nicht im Repository liegen. WebP und HEIC kann Java nicht schreiben; diese Dateien liegen unter
 * {@code src/test/resources/bilder/} bzw. {@code heic/} und sind mit libvips in einem Linux-Container erzeugt (Herkunft
 * in {@code bilder/erzeugen.sh}).
 */
public final class TestImages {

    /** 15 MiB: größte erlaubte Datei (Regel Backend: genau die Grenze ist erlaubt). */
    public static final int MAX_BYTES = 15 * 1024 * 1024;

    /** WebP 48 × 32, einfarbig, ohne Metadaten. */
    public static final String WEBP = "/bilder/beispiel.webp";

    /** HEIC 64 × 48, einfarbig (aus dem Vorversuch, {@code HeicConversionTest}). */
    public static final String HEIC = "/heic/beispiel.heic";

    /**
     * JPEG, gespeichert 64 × 32 mit EXIF-Ausrichtung 6 (um 90° im Uhrzeigersinn drehen, angezeigt also 32 × 64), dazu
     * GPS-Position, Kamerahersteller {@link #EXIF_MAKE} und XMP mit {@link #XMP_MARKER}.
     */
    public static final String JPEG_EXIF = "/bilder/drehung-gps.jpg";

    /** Text im EXIF-Feld {@code Make} von {@link #JPEG_EXIF}; darf im Ergebnis nicht mehr vorkommen. */
    public static final String EXIF_MAKE = "Testkamera";

    /** Text im XMP von {@link #JPEG_EXIF}; darf im Ergebnis nicht mehr vorkommen. */
    public static final String XMP_MARKER = "Geschenktest";

    private TestImages() {}

    /** Datei aus {@code src/test/resources}. */
    public static byte[] resource(String name) {
        try (InputStream in = TestImages.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("Testbild fehlt: " + name);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** JPEG ohne Metadaten, einfarbig. */
    public static byte[] jpeg(int width, int height) {
        return write(filled(width, height, BufferedImage.TYPE_INT_RGB, new Color(200, 80, 40)), "jpg");
    }

    /** JPEG mit Rauschen (die Daten lassen sich kaum komprimieren); Grundlage für ein abgeschnittenes JPEG. */
    public static byte[] noisyJpeg(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(42);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, random.nextInt(0x1000000));
            }
        }
        return write(image, "jpg");
    }

    /** PNG mit Alphakanal: linke Hälfte durchsichtig, rechte halb durchsichtig grün. */
    public static byte[] pngWithAlpha(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0, 160, 60, 128));
        g.fillRect(width / 2, 0, width - width / 2, height);
        g.dispose();
        return write(image, "png");
    }

    /** PNG ohne Alphakanal, einfarbig. */
    public static byte[] png(int width, int height) {
        return write(filled(width, height, BufferedImage.TYPE_INT_RGB, new Color(30, 90, 200)), "png");
    }

    /**
     * PNG mit 1 Bit je Pixel, einfarbig: sehr viele Pixel bei wenigen Kilobyte (wie eine „Dekompressionsbombe“), z. B.
     * 8000 × 7000 = 56 Megapixel.
     */
    public static byte[] hugePng(int width, int height) {
        return write(new BufferedImage(width, height, BufferedImage.TYPE_BYTE_BINARY), "png");
    }

    /** GIF (kein erlaubtes Format). */
    public static byte[] gif(int width, int height) {
        return write(filled(width, height, BufferedImage.TYPE_INT_RGB, Color.ORANGE), "gif");
    }

    /** Ein gültiges kleines JPEG, hinter dem Ende des Bildes mit Nullen auf genau {@code size} Byte aufgefüllt. */
    public static byte[] jpegOfSize(int size) {
        byte[] jpeg = jpeg(32, 32);
        if (jpeg.length > size) {
            throw new IllegalArgumentException("JPEG schon größer als " + size);
        }
        return Arrays.copyOf(jpeg, size);
    }

    /** Text, der kein Bild ist (z. B. als {@code foto.jpg} hochgeladen). */
    public static byte[] text(int size) {
        byte[] line = "Das ist kein Bild, nur Text.\n".getBytes(StandardCharsets.US_ASCII);
        byte[] result = new byte[size];
        for (int i = 0; i < size; i++) {
            result[i] = line[i % line.length];
        }
        return result;
    }

    /** Die ersten {@code length} Bytes (abgeschnittene Datei). */
    public static byte[] truncated(byte[] data, int length) {
        return Arrays.copyOf(data, length);
    }

    /** Ob die Bytes die Zeichenfolge enthalten (z. B. Reste von EXIF oder XMP im Ergebnis). */
    public static boolean contains(byte[] data, String text) {
        byte[] needle = text.getBytes(StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i + needle.length <= data.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static BufferedImage filled(int width, int height, int type, Color color) {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }

    private static byte[] write(BufferedImage image, String format) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(image, format, out)) {
                throw new IllegalStateException("kein Schreiber für " + format);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
