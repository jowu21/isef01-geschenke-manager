// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Anlässe: Reihenfolge von {@code GET /occasions} mit eigenen Anlässen (Vertrag listOccasions: Geburtstag,
 * Weihnachten, danach eigene nach {@code nextDate}, vorbeigegangene zuletzt).
 */
@IntegrationTest
@DisplayName("Anlässe: Liste mit eigenen Anlässen")
class ListOccasionsTest extends GiftApiTestBase {

    @Test
    @DisplayName("Vertrag listOccasions: feste zuerst (auch wenn ein eigener früher ist), dann eigene nach nextDate,"
            + " jährliche nach ihrem nächsten Vorkommen, vorbeigegangene einmalige zuletzt")
    void customOccasionsSortedByNextDate() {
        createOccasion(anna, "Vorbei 1", "2026-01-10", "ONCE");
        createOccasion(anna, "Jänner jährlich", "2020-01-15", "YEARLY");
        createOccasion(anna, "Silvester einmalig", "2026-12-31", "ONCE");
        createOccasion(anna, "Heute jährlich", "2000-11-21", "YEARLY");
        createOccasion(anna, "Vorbei 2", "2025-05-05", "ONCE");
        createOccasion(anna, "Morgen einmalig", "2026-11-22", "ONCE");

        List<String> names =
                listOccasions(anna).stream().map(o -> o.path("name").asString()).toList();

        assertThat(names.subList(0, 6))
                .containsExactly(
                        "Geburtstag",
                        "Weihnachten",
                        "Heute jährlich",
                        "Morgen einmalig",
                        "Silvester einmalig",
                        "Jänner jährlich");
        assertThat(names.subList(6, 8)).containsExactlyInAnyOrder("Vorbei 1", "Vorbei 2");
    }

    @Test
    @DisplayName("QZ-17: Reihenfolge folgt der Uhr – nach dem Termin rutscht ein einmaliger Anlass ans Ende")
    void orderFollowsClock() {
        createOccasion(anna, "Neujahr einmalig", "2027-01-01", "ONCE");
        createOccasion(anna, "November jährlich", "2020-11-20", "YEARLY");

        assertThat(customNames()).containsExactly("Neujahr einmalig", "November jährlich");

        clock.setToday(LocalDate.of(2027, 1, 2));

        assertThat(customNames()).containsExactly("November jährlich", "Neujahr einmalig");
    }

    private List<String> customNames() {
        return customOccasions(anna).stream()
                .map(o -> o.path("name").asString())
                .toList();
    }
}
