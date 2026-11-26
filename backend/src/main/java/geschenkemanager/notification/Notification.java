// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import geschenkemanager.gift.GiftStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Eine Benachrichtigung, wie die API sie zeigt (Schema {@code Notification} in {@code openapi.yaml}).
 *
 * @param id Kennung
 * @param type Art
 * @param issuedOn Tag, an dem sie entstanden ist. Bei Weihnachten der Stichtag (01., 08., 15. oder 22.12.)
 * @param occasionDate Termin, an den sie erinnert
 * @param occasionName Name des Anlasses
 * @param read ob sie als gelesen markiert ist
 * @param entries je zugewiesener Person eine Zeile, beim Geburtstag genau eine. Bei jedem Abruf neu berechnet
 */
public record Notification(
        UUID id,
        NotificationType type,
        LocalDate issuedOn,
        LocalDate occasionDate,
        String occasionName,
        boolean read,
        List<Entry> entries) {

    /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
    public Notification {
        entries = List.copyOf(entries);
    }

    /**
     * Zeile für eine Person.
     *
     * @param personId Kennung der Person
     * @param personName Name der Person
     * @param bestState weitester Stand für dieses Vorkommen des Anlasses
     * @param gifts alle Ideen der Person, dazu ihre Geschenke und vergangenen Geschenke für dieses Vorkommen
     */
    public record Entry(UUID personId, String personName, BestState bestState, List<GiftLine> gifts) {

        /** Kopiert die Liste, damit sie nachträglich nicht mehr verändert werden kann. */
        public Entry {
            gifts = List.copyOf(gifts);
        }
    }

    /**
     * Ein Eintrag in der Zeile einer Person, in Kurzform.
     *
     * @param id Kennung des Eintrags
     * @param title Titel
     * @param status Status
     * @param occasionName „geplant für“ bzw. Anlass des Eintrags oder {@code null}
     */
    public record GiftLine(UUID id, String title, GiftStatus status, String occasionName) {}
}
