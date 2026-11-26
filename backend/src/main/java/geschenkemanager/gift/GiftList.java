// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.person.Birthday;
import java.util.List;

/**
 * Gesamtliste (E11.1, Schema {@code GiftList} in {@code openapi.yaml}): alle Personen mit ihren Einträgen, zum Ansehen
 * und Drucken.
 *
 * @param persons alle Personen des Kontos, sortiert nach Name wie die Personenliste
 */
public record GiftList(List<PersonEntries> persons) {

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    public GiftList {
        persons = List.copyOf(persons);
    }

    /**
     * Eine Person mit ihren Einträgen, nach Status in drei Gruppen. Bewusst ohne Kennung und ohne Notiz (E11.1: mit
     * Beschreibungen, ohne Notizen). Jede Gruppe ist sortiert wie {@code GET /gifts}.
     *
     * @param name Name
     * @param relation Beziehung
     * @param birthday Geburtstag oder {@code null}
     * @param ideas Ideen
     * @param gifts Geschenke (in Arbeit oder fertig)
     * @param given vergangene Geschenke
     */
    public record PersonEntries(
            String name, String relation, Birthday birthday, List<Gift> ideas, List<Gift> gifts, List<Gift> given) {

        /** Kopiert die Listen, damit sie nachträglich nicht mehr verändert werden können. */
        public PersonEntries {
            ideas = List.copyOf(ideas);
            gifts = List.copyOf(gifts);
            given = List.copyOf(given);
        }
    }
}
