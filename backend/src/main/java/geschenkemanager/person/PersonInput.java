// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.person;

import java.util.List;
import java.util.UUID;

/**
 * Eingabe für das Anlegen und Ändern einer Person, so wie sie im Body steht ({@code PersonCreate} und
 * {@code PersonUpdate} in {@code openapi.yaml}), noch ungeprüft. Alles darf {@code null} sein; ob das erlaubt ist,
 * entscheidet der {@link PersonValidator}.
 *
 * @param name Name
 * @param relation Beziehung
 * @param birthday Geburtstag
 * @param note Notiz
 * @param occasionIds zugewiesene Anlässe
 * @param tagIds Tags
 */
record PersonInput(
        String name, String relation, BirthdayInput birthday, String note, List<UUID> occasionIds, List<UUID> tagIds) {

    /**
     * Geburtstag, wie er im Body steht.
     *
     * @param day Tag
     * @param month Monat
     * @param year Jahr
     */
    record BirthdayInput(Integer day, Integer month, Integer year) {}
}
