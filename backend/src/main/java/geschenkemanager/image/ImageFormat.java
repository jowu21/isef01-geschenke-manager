// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

/**
 * Die Bildformate, die hochgeladen werden dürfen (E8.2, ENT-06), je mit dem Leser von libvips, der sie öffnet.
 *
 * <p>Das Format wird an den ersten Bytes der Datei erkannt (Magic Bytes): Jedes Format beginnt mit einer festen
 * Kennung. Dateiname und {@code Content-Type} zählen nicht, denn beides legt der Absender frei fest. Eine Textdatei
 * namens {@code foto.jpg} ist deshalb kein JPEG, ein PNG namens {@code foto.heic} bleibt ein PNG.
 */
public enum ImageFormat {
    JPEG("jpegload"),
    PNG("pngload"),
    WEBP("webpload"),
    HEIC("heifload");

    /** So viele Bytes vom Anfang der Datei genügen für {@link #detect(byte[])}. */
    public static final int HEADER_BYTES = 12;

    /**
     * Kennungen (Brands) im Kopf einer HEIF-Datei, die für HEIC stehen, also für Bilder mit dem Verfahren HEVC, wie
     * sie ein iPhone aufnimmt. {@code mif1} und {@code msf1} sind die allgemeinen Kennungen für ein Bild bzw. eine
     * Bildfolge. Nicht dabei ist {@code avif}: AVIF ist kein erlaubtes Format.
     */
    private static final Set<String> HEIC_BRANDS =
            Set.of("heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "mif1", "msf1");

    private final String loader;

    ImageFormat(String loader) {
        this.loader = loader;
    }

    /** Name des Lesers von libvips für dieses Format, z. B. {@code jpegload}. */
    public String loader() {
        return loader;
    }

    /**
     * Erkennt das Format am Anfang der Datei; leer, wenn es keines der erlaubten ist (auch bei einer leeren Datei).
     *
     * <ul>
     *   <li>JPEG: {@code FF D8 FF}
     *   <li>PNG: {@code 89 50 4E 47 0D 0A 1A 0A} (darin die Buchstaben „PNG“)
     *   <li>WebP: {@code RIFF}, vier Byte Länge, {@code WEBP}
     *   <li>HEIC: vier Byte Länge, {@code ftyp}, dann die Kennung, z. B. {@code heic}
     * </ul>
     *
     * @param head die ersten Bytes der Datei, mindestens {@link #HEADER_BYTES}, wenn die Datei so lang ist
     */
    public static Optional<ImageFormat> detect(byte[] head) {
        if (startsWith(head, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(JPEG);
        }
        if (startsWith(head, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of(PNG);
        }
        if (head.length >= HEADER_BYTES) {
            String first = text(head, 0);
            String second = text(head, 4);
            String third = text(head, 8);
            if (first.equals("RIFF") && third.equals("WEBP")) {
                return Optional.of(WEBP);
            }
            if (second.equals("ftyp") && HEIC_BRANDS.contains(third)) {
                return Optional.of(HEIC);
            }
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] head, int... expected) {
        if (head.length < expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((head[i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    /** Vier Bytes ab {@code offset} als Text. */
    private static String text(byte[] head, int offset) {
        return new String(head, offset, 4, StandardCharsets.ISO_8859_1);
    }
}
