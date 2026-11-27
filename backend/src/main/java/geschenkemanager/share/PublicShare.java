// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import java.util.List;

/**
 * Öffentliche Ansicht eines Teilen-Links (Schema {@code PublicShare} in {@code openapi.yaml}). Sie enthält nur, was
 * QZ-10 erlaubt: je Idee Titel, Link, Bild und Name des Anlasses. Keine Namen, Beschreibungen, Aufgaben, Kennungen oder
 * Daten. Deshalb gibt es dafür eigene Typen und nicht die der angemeldeten API.
 *
 * @param persons die Personen in der beim Anlegen gesendeten Reihenfolge
 */
public record PublicShare(List<PersonGroup> persons) {

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    public PublicShare {
        persons = List.copyOf(persons);
    }

    /**
     * Die Ideen einer Person.
     *
     * @param label „Person 1“, „Person 2“ … statt des Namens
     * @param items die Ideen in der Reihenfolge von {@code GET /gifts} zum Zeitpunkt des Anlegens
     */
    public record PersonGroup(String label, List<Item> items) {

        /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
        public PersonGroup {
            items = List.copyOf(items);
        }
    }

    /**
     * Eine geteilte Idee.
     *
     * @param title Titel
     * @param url Link oder {@code null}
     * @param imageUrl Adresse der Bildkopie ({@code /api/v1/public/shares/{token}/images/{imageId}}) oder {@code null}
     *     ohne Bild
     * @param occasionName Name des Anlasses, für den die Idee geplant war, oder {@code null}
     */
    public record Item(String title, String url, String imageUrl, String occasionName) {}
}
