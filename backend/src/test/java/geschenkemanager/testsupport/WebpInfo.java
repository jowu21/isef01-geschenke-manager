// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Liest aus einer WebP-Datei Breite, Höhe und die Namen der Abschnitte (Chunks), ohne das Bild zu dekodieren. Java
 * selbst kann WebP nicht lesen; für die Tests genügt der Kopf.
 *
 * <p>Aufbau (Google, „WebP Container Specification“): {@code RIFF}, 4 Byte Länge, {@code WEBP}, danach Abschnitte
 * mit 4 Zeichen Name, 4 Byte Länge (little endian) und Inhalt, auf gerade Länge aufgefüllt. Die Größe steht in
 * {@code VP8X} (erweitert), {@code VP8 } (verlustbehaftet) oder {@code VP8L} (verlustfrei). Metadaten stünden in
 * {@code EXIF} und {@code XMP }.
 *
 * @param width Breite in Pixeln
 * @param height Höhe in Pixeln
 * @param chunks Namen aller Abschnitte in der Reihenfolge der Datei
 */
public record WebpInfo(int width, int height, List<String> chunks) {

    /** Zerlegt die Bytes; schlägt mit {@link IllegalArgumentException} fehl, wenn es kein WebP ist. */
    public static WebpInfo of(byte[] data) {
        if (!isWebp(data)) {
            throw new IllegalArgumentException("keine WebP-Datei (RIFF/WEBP fehlt)");
        }
        List<String> chunks = new ArrayList<>();
        int width = -1;
        int height = -1;
        int pos = 12;
        while (pos + 8 <= data.length) {
            String name = new String(data, pos, 4, StandardCharsets.US_ASCII);
            int size = le32(data, pos + 4);
            int start = pos + 8;
            if (size < 0 || start + size > data.length) {
                throw new IllegalArgumentException("Abschnitt " + name + " länger als die Datei");
            }
            chunks.add(name);
            switch (name) {
                case "VP8X" -> {
                    width = le24(data, start + 4) + 1;
                    height = le24(data, start + 7) + 1;
                }
                case "VP8 " -> {
                    if (width < 0) {
                        // 3 Byte Rahmenkopf, 3 Byte Startcode 9d 01 2a, dann je 14 Bit Breite und Höhe
                        width = le16(data, start + 6) & 0x3FFF;
                        height = le16(data, start + 8) & 0x3FFF;
                    }
                }
                case "VP8L" -> {
                    if (width < 0) {
                        // 1 Byte Kennung 0x2f, dann je 14 Bit Breite - 1 und Höhe - 1
                        int bits = le32(data, start + 1);
                        width = (bits & 0x3FFF) + 1;
                        height = ((bits >>> 14) & 0x3FFF) + 1;
                    }
                }
                default -> {}
            }
            pos = start + size + (size & 1);
        }
        if (width < 0) {
            throw new IllegalArgumentException("kein Bildabschnitt (VP8X, VP8, VP8L) in " + chunks);
        }
        return new WebpInfo(width, height, List.copyOf(chunks));
    }

    /** Ob die Bytes mit {@code RIFF….WEBP} beginnen. */
    public static boolean isWebp(byte[] data) {
        return data.length > 12
                && new String(data, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(data, 8, 4, StandardCharsets.US_ASCII).equals("WEBP");
    }

    private static int le16(byte[] data, int pos) {
        return (data[pos] & 0xFF) | (data[pos + 1] & 0xFF) << 8;
    }

    private static int le24(byte[] data, int pos) {
        return le16(data, pos) | (data[pos + 2] & 0xFF) << 16;
    }

    private static int le32(byte[] data, int pos) {
        return le24(data, pos) | (data[pos + 3] & 0xFF) << 24;
    }
}
