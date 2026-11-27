// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.image;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.FileSystemUtils;

/**
 * Ablage der Bilddateien (ENT-06): {@code {Bildverzeichnis}/{Konto}/{imageId}.webp}. In der Datenbank steht nur die
 * {@code imageId}, am Eintrag ({@code gift.image_id}) bzw. an der Kopie im Teilen-Link ({@code share_item.image_id}).
 *
 * <p>Der Ordner je Konto hält die Bilder der Konten auseinander, und mit dem Konto lässt sich alles auf einmal löschen
 * (R.7). Die Kopien für Teilen-Links liegen im selben Ordner.
 *
 * <p><b>Datei und Datenbank gehören zusammen, liegen aber nicht in derselben Transaktion.</b> Deshalb gilt überall
 * dieselbe Reihenfolge: Eine neue Datei entsteht, bevor die Datenbank sie nennt, und wird wieder gelöscht, wenn das
 * Speichern scheitert. Eine alte Datei wird erst gelöscht, nachdem die Änderung in der Datenbank feststeht
 * ({@link #deleteAfterCommit}). Schlimmstenfalls bleibt so eine Datei übrig, die niemand mehr nennt. Nie nennt die
 * Datenbank ein Bild, dessen Datei schon weg ist.
 */
@Component
public class ImageStore {

    private static final Logger LOG = LoggerFactory.getLogger(ImageStore.class);

    private final Path dir;

    /** Ordner für Zwischendateien während einer Umwandlung, im Bildverzeichnis. */
    private final Path workRoot;

    ImageStore(ImageProperties properties) {
        this.dir = properties.dir();
        this.workRoot = dir.resolve("tmp");
        // Reste einer Umwandlung, die ein Absturz oder Neustart unterbrochen hat
        deleteRecursively(workRoot);
    }

    // ---------------------------------------------------------------- Arbeitsordner

    /**
     * Legt einen leeren Arbeitsordner für eine Umwandlung an. Er liegt im Bildverzeichnis und damit auf demselben
     * Datenträger wie die Ablage: Das fertige Bild wird am Ende nur umbenannt ({@link #save}), nicht kopiert, und ist
     * deshalb in der Ablage nie halb geschrieben zu sehen.
     */
    public Path newWorkDir() {
        try {
            Files.createDirectories(workRoot);
            return Files.createTempDirectory(workRoot, "upload-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Löscht einen Arbeitsordner mit allem darin. */
    public void deleteWorkDir(Path workDir) {
        deleteRecursively(workDir);
    }

    // ---------------------------------------------------------------- schreiben und lesen

    /** Verschiebt ein fertiges WebP aus dem Arbeitsordner in die Ablage des Kontos. */
    public void save(UUID accountId, UUID imageId, Path webp) {
        try {
            Files.createDirectories(accountDir(accountId));
            Files.move(webp, file(accountId, imageId), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Kopiert ein Bild des Kontos unter einer neuen Kennung (Kopie für einen Teilen-Link). */
    public void copy(UUID accountId, UUID from, UUID to) {
        try {
            Files.copy(file(accountId, from), file(accountId, to));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Die Datei zu einem Bild des Kontos; leer, wenn es sie nicht gibt. */
    public Optional<Path> find(UUID accountId, UUID imageId) {
        Path file = file(accountId, imageId);
        return Files.isRegularFile(file) ? Optional.of(file) : Optional.empty();
    }

    // ---------------------------------------------------------------- löschen

    /** Löscht die Datei eines Bildes sofort. Fehlt sie schon, ist das kein Fehler. */
    public void delete(UUID accountId, UUID imageId) {
        try {
            Files.deleteIfExists(file(accountId, imageId));
        } catch (IOException e) {
            // Die Anfrage soll daran nicht scheitern: In der Datenbank ist das Bild schon weg.
            LOG.error("Bilddatei {} von Konto {} ließ sich nicht löschen", imageId, accountId, e);
        }
    }

    /**
     * Löscht die Dateien dieser Bilder, sobald die laufende Transaktion erfolgreich abgeschlossen ist, noch im selben
     * Aufruf und bevor die Antwort hinausgeht. Wird die Transaktion zurückgerollt, bleiben die Dateien liegen: Die
     * Datenbank nennt sie dann weiterhin.
     */
    public void deleteAfterCommit(UUID accountId, Collection<UUID> imageIds) {
        List<UUID> ids = List.copyOf(imageIds);
        if (ids.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ids.forEach(imageId -> delete(accountId, imageId));
            }
        });
    }

    /**
     * Gegenstück zu {@link #deleteAfterCommit} für eine Datei, die innerhalb der laufenden Transaktion neu entsteht:
     * Wird die Transaktion zurückgerollt, wird die Datei wieder gelöscht, sonst bleibt sie.
     */
    public void deleteOnRollback(UUID accountId, UUID imageId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    delete(accountId, imageId);
                }
            }
        });
    }

    /** Löscht alle Bilder des Kontos samt seinem Ordner, sobald die laufende Transaktion abgeschlossen ist (R.7). */
    public void deleteAccountAfterCommit(UUID accountId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteRecursively(accountDir(accountId));
            }
        });
    }

    // ---------------------------------------------------------------- Hilfen

    /** Ordner des Kontos im Bildverzeichnis. */
    private Path accountDir(UUID accountId) {
        return dir.resolve(accountId.toString());
    }

    /** Ort der Datei. Beide Teile sind Kennungen (UUID), ein Pfad aus der Anfrage kommt hier nie an. */
    private Path file(UUID accountId, UUID imageId) {
        return accountDir(accountId).resolve(imageId + ".webp");
    }

    private static void deleteRecursively(Path path) {
        try {
            FileSystemUtils.deleteRecursively(path);
        } catch (IOException e) {
            LOG.error("{} ließ sich nicht löschen", path, e);
        }
    }
}
