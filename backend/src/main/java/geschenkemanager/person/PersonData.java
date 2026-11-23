// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import java.util.List;
import java.util.UUID;

/**
 * Geprüfte und bereinigte Angaben zu einer Person, bereit zum Speichern: Texte ohne Leerzeichen am Rand, eine leere
 * Notiz ist {@code null}, alle Anlässe gehören zum eigenen Konto.
 *
 * @param name Name
 * @param relation Beziehung
 * @param birthday Geburtstag oder {@code null}
 * @param note Notiz oder {@code null}
 * @param occasionIds zugewiesene Anlässe, ohne Wiederholungen
 */
record PersonData(String name, String relation, Birthday birthday, String note, List<UUID> occasionIds) {

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    PersonData {
        occasionIds = List.copyOf(occasionIds);
    }
}
