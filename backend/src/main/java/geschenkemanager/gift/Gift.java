// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.common.WebConfiguration;
import geschenkemanager.occasion.Occasion;
import geschenkemanager.occasion.OccasionKind;
import geschenkemanager.person.Birthday;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Ein Eintrag (Idee, Geschenk oder vergangenes Geschenk), wie die API ihn zeigt (Schema {@code Gift} in
 * {@code openapi.yaml}).
 *
 * @param id Kennung
 * @param personId Person, für die der Eintrag ist
 * @param status Status, bei Geschenken aus den Aufgaben abgeleitet
 * @param title Titel
 * @param description Beschreibung oder {@code null}
 * @param url Link oder {@code null}
 * @param imageUrl Adresse des Bildes ({@code /api/v1/gifts/{id}/image?v={imageId}}) oder {@code null} ohne Bild
 * @param occasionId Anlass („geplant für“ bei Ideen) oder {@code null}
 * @param occasionName Name des Anlasses; bei vergangenen Geschenken auch nach dem Löschen des Anlasses
 * @param plannedDate nächster Termin des Anlasses für diese Person; wird bei jedem Abruf berechnet, nie gespeichert
 * @param givenDate Tag des Verschenkens oder {@code null}
 * @param reaction Reaktion 1 bis 5 oder {@code null}
 * @param tagIds Tags des Eintrags (E12.3) in der Reihenfolge von {@code GET /tags}
 * @param tasks Aufgaben in der Reihenfolge des Anlegens
 * @param createdAt Zeitpunkt des Anlegens (UTC)
 */
public record Gift(
        UUID id,
        UUID personId,
        GiftStatus status,
        String title,
        String description,
        String url,
        String imageUrl,
        UUID occasionId,
        String occasionName,
        LocalDate plannedDate,
        LocalDate givenDate,
        Integer reaction,
        List<UUID> tagIds,
        List<Task> tasks,
        OffsetDateTime createdAt) {

    /** Kopiert die Listen, damit sie nachträglich nicht mehr verändert werden können. */
    public Gift {
        tagIds = List.copyOf(tagIds);
        tasks = List.copyOf(tasks);
    }

    /** Baut die Antwort aus einer Zeile, den Aufgaben und den Tags; Status und nächster Termin hängen von heute ab. */
    static Gift of(GiftRepository.Row row, List<Task> tasks, List<UUID> tagIds, LocalDate today) {
        Occasion occasion = row.occasion();
        return new Gift(
                row.id(),
                row.personId(),
                status(row.phase(), tasks),
                row.title(),
                row.description(),
                row.url(),
                imageUrl(row.id(), row.imageId()),
                occasion == null ? null : occasion.id(),
                occasion == null ? row.keptOccasionName() : occasion.name(),
                row.phase() == Phase.GIVEN ? null : plannedDate(occasion, row.personBirthday(), today),
                row.givenDate(),
                row.reaction(),
                tagIds,
                tasks,
                row.createdAt());
    }

    /**
     * Adresse des Bildes, direkt im Browser nutzbar (z. B. in {@code <img src>}). Hinter {@code ?v=} steht die Kennung
     * des Bildes: Ein neues Bild hat damit eine neue Adresse, und der Browser zeigt kein altes aus seinem
     * Zwischenspeicher.
     */
    static String imageUrl(UUID giftId, UUID imageId) {
        return imageId == null ? null : WebConfiguration.API_PREFIX + "/gifts/" + giftId + "/image?v=" + imageId;
    }

    /** Ein Geschenk ist fertig, wenn es mindestens eine Aufgabe hat und alle erledigt sind (ENT-01). */
    static GiftStatus status(Phase phase, List<Task> tasks) {
        return switch (phase) {
            case IDEA -> GiftStatus.IDEA;
            case GIVEN -> GiftStatus.GIVEN;
            case GIFT ->
                !tasks.isEmpty() && tasks.stream().allMatch(Task::done) ? GiftStatus.READY : GiftStatus.IN_PROGRESS;
        };
    }

    /**
     * Nächster Termin des Anlasses für die Person: beim Geburtstag ihr nächster Geburtstag, sonst das nächste
     * Vorkommen des Anlasses; {@code null} ohne Anlass, ohne Geburtstag oder wenn ein einmaliger Anlass vorbei ist.
     */
    static LocalDate plannedDate(Occasion occasion, Birthday birthday, LocalDate today) {
        if (occasion == null) {
            return null;
        }
        if (occasion.kind() == OccasionKind.BIRTHDAY) {
            return birthday == null ? null : birthday.next(today);
        }
        return occasion.nextDate(today);
    }
}
