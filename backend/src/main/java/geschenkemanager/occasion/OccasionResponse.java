// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Ein Anlass, wie die API ihn zeigt (Schema {@code Occasion} in {@code openapi.yaml}).
 *
 * @param id Kennung
 * @param kind Art des Anlasses
 * @param name Name für die Anzeige
 * @param date eigenes Datum; bei den festen Anlässen immer {@code null}
 * @param recurrence Wiederholung; die festen Anlässe sind jährlich
 * @param nextDate nächstes Vorkommen ab heute; {@code null} beim Geburtstag und bei einem vorbeigegangenen einmaligen
 *     Anlass; wird bei jedem Abruf berechnet, nie gespeichert
 * @param personIds zugewiesene Personen
 */
public record OccasionResponse(
        UUID id,
        OccasionKind kind,
        String name,
        LocalDate date,
        Recurrence recurrence,
        LocalDate nextDate,
        List<UUID> personIds) {

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    public OccasionResponse {
        personIds = List.copyOf(personIds);
    }

    static OccasionResponse of(Occasion occasion, LocalDate today, List<UUID> personIds) {
        return new OccasionResponse(
                occasion.id(),
                occasion.kind(),
                occasion.name(),
                occasion.date(),
                occasion.recurrence(),
                occasion.nextDate(today),
                personIds);
    }
}
