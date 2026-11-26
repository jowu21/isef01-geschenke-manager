// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Vorversuch zu den Bildern (ENT-06: „HEIC früh auf Machbarkeit prüfen“): Lässt sich ein HEIC-Bild, wie es ein iPhone
 * aufnimmt, am Server in WebP umwandeln? Reines Java kann HEIC nicht lesen. Geplant ist deshalb das Programm
 * {@code vips} (libvips) mit libheif und dem Decoder libde265, aufgerufen als eigener Prozess mit Zeitgrenze.
 *
 * <p>Dieser Test zeigt genau diesen Aufruf an einer kleinen Beispieldatei. Er braucht {@code vips} auf dem Rechner:
 * In der CI wird es vor den Tests installiert (dort muss der Test laufen), im Docker-Image prüft dieselbe Umwandlung
 * das Bauen des Images. Auf einem Entwicklungsrechner ohne {@code vips} wird der Test übersprungen.
 *
 * <p>Noch kein Produktivcode: Den Endpunkt für Bilder, Größe, Formatprüfung und Fehlerfälle bringt der nächste Schritt.
 */
@DisplayName("Vorversuch Bilder: HEIC nach WebP mit libvips")
class HeicConversionTest {

    /** Beispielbild 64 × 48 Pixel, einfarbig, mit {@code heif-enc} (libheif, x265) aus einem PNG erzeugt. */
    static final String SAMPLE = "/heic/beispiel.heic";

    @Test
    @DisplayName("ENT-06: vips wandelt die HEIC-Beispieldatei in eine WebP-Datei um (Qualität 80, ohne Metadaten)")
    void convertsHeicToWebp(@TempDir Path dir) throws IOException, InterruptedException {
        // GitHub setzt in jedem Lauf CI=true. Dort darf der Test nicht still ausfallen.
        boolean ci = System.getenv("CI") != null;
        assumeTrue(ci || vipsInstalled(), "vips ist auf diesem Rechner nicht installiert");

        Path heic = dir.resolve("beispiel.heic");
        try (InputStream sample = getClass().getResourceAsStream(SAMPLE)) {
            assertThat(sample).as("Beispieldatei %s", SAMPLE).isNotNull();
            Files.copy(sample, heic);
        }
        Path webp = dir.resolve("ergebnis.webp");
        Path log = dir.resolve("vips.log");

        // Die Optionen stehen bei vips in eckigen Klammern hinter dem Namen der Zieldatei.
        Process vips = new ProcessBuilder("vips", "copy", heic.toString(), webp + "[Q=80,strip]")
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        boolean finished = vips.waitFor(30, TimeUnit.SECONDS);
        if (!finished) {
            vips.destroyForcibly();
        }

        assertThat(finished).as("vips fertig innerhalb von 30 s").isTrue();
        assertThat(vips.exitValue())
                .as("Ausgabe von vips: %s", Files.readString(log))
                .isZero();
        // Eine WebP-Datei beginnt mit „RIFF“, vier Byte Länge und „WEBP“.
        byte[] result = Files.readAllBytes(webp);
        assertThat(result.length).as("Größe der WebP-Datei").isGreaterThan(12);
        assertThat(new String(result, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("RIFF");
        assertThat(new String(Arrays.copyOfRange(result, 8, 12), StandardCharsets.US_ASCII))
                .isEqualTo("WEBP");
    }

    /** Ob sich {@code vips} starten lässt. */
    private static boolean vipsInstalled() throws InterruptedException {
        try {
            Process process = new ProcessBuilder("vips", "--version")
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        }
    }
}
