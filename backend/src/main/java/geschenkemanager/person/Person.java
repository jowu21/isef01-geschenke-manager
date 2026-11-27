// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Eine Person, wie sie gespeichert ist und wie die API sie zeigt (Schema {@code Person} in {@code openapi.yaml}).
 *
 * @param id Kennung
 * @param name Name
 * @param relation Beziehung
 * @param birthday Geburtstag oder {@code null}
 * @param note Notiz oder {@code null}
 * @param occasionIds Anlässe, denen die Person zugewiesen ist
 * @param tagIds Tags der Person (ihre Interessen, E12.3) in der Reihenfolge von {@code GET /tags}
 * @param age heutiges Alter; {@code null} ohne Geburtsjahr; wird bei jedem Abruf berechnet, nie gespeichert
 * @param nextBirthday nächster Geburtstag ab heute; wird bei jedem Abruf berechnet, nie gespeichert
 */
public record Person(
        UUID id,
        String name,
        String relation,
        Birthday birthday,
        String note,
        List<UUID> occasionIds,
        List<UUID> tagIds,
        Integer age,
        LocalDate nextBirthday) {

    /** Kopiert die Listen, damit sie nachträglich nicht mehr verändert werden können. */
    public Person {
        occasionIds = List.copyOf(occasionIds);
        tagIds = List.copyOf(tagIds);
    }
}
