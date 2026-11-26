// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.GiftBody;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.NotificationApiTestBase;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Inhalt einer Benachrichtigung (E6.2, E6.6, E7.1; Schema {@code Notification}, {@code BestState}): {@code entries}
 * werden bei jedem Abruf berechnet, je zugewiesener Person eine Zeile, auch ohne Eintrag ({@code NONE}). Gezählt
 * werden Ideen ohne „geplant für“ oder für diesen Anlass, Geschenke für diesen Anlass und vergangene Geschenke für
 * diesen Anlass mit {@code givenDate} strikt nach dem vorherigen Vorkommen (Regel Backend). In {@code gifts} stehen
 * alle Ideen der Person, auch die für andere Anlässe.
 */
@IntegrationTest
@DisplayName("Benachrichtigungen: Inhalt und bester Stand")
class NotificationEntriesTest extends NotificationApiTestBase {

    @Test
    @DisplayName("BestState, Weihnachten 2026 (vorheriges Vorkommen 24.12.2025): je Stufe eine Person; Ideen für andere"
            + " Anlässe nur in gifts; am 24.12.2025 verschenkt zählt zum Vorjahr, am 25.12.2025 schon; Inhalt beim"
            + " Abruf neu berechnet (gleiche Meldung)")
    void christmasBestStatePerLevel() {
        clock.setToday(LocalDate.of(2026, 12, 1));
        String christmas = christmasId(anna);
        String wedding = createOccasion(anna, "Hochzeit", "2027-05-01", "ONCE");
        String nora = christmasPerson(anna, "Nora");
        String ida = christmasPerson(anna, "Ida");
        String olga = christmasPerson(anna, "Olga");
        String pia = christmasPerson(anna, "Pia");
        String rita = christmasPerson(anna, "Rita");
        String gina = christmasPerson(anna, "Gina");
        String vera = christmasPerson(anna, "Vera");

        JsonNode before = onlyNotification(anna);
        assertThat(before.path("entries")).hasSize(7);
        before.path("entries")
                .forEach(e -> assertThat(e.path("bestState").asString()).isEqualTo("NONE"));

        JsonNode idaIdea = createIdea(anna, ida, "Buch");
        JsonNode olgaIdea = createIdea(anna, olga, "Kleid", wedding);
        JsonNode piaGift = inProgressGift(anna, pia, "Rad", christmas);
        inProgressGift(anna, pia, "Torte", wedding);
        JsonNode ritaGift = readyGift(anna, rita, "Uhr", christmas);
        JsonNode ritaIdea = createIdea(anna, rita, "Schal");
        JsonNode ginaGiven = createGift(
                anna, GiftBody.create(gina, "Tee").givenDate("2025-12-25").occasionId(christmas));
        givenGift(anna, gina, "Ohne Anlass", "2026-11-01");
        createGift(anna, GiftBody.create(vera, "Socken").givenDate("2025-12-24").occasionId(christmas));

        JsonNode after = onlyNotification(anna);

        assertThat(id(after)).isEqualTo(id(before));
        assertThat(entryOf(after, nora).path("bestState").asString()).isEqualTo("NONE");
        assertEmptyList(entryOf(after, nora).path("gifts"));
        assertThat(entryOf(after, ida).path("bestState").asString()).isEqualTo("IDEA");
        assertThat(giftIds(entryOf(after, ida))).containsExactly(id(idaIdea));
        assertThat(entryOf(after, olga).path("bestState").asString()).isEqualTo("NONE");
        assertThat(giftIds(entryOf(after, olga))).containsExactly(id(olgaIdea));
        assertThat(giftOf(entryOf(after, olga), id(olgaIdea))
                        .path("occasionName")
                        .asString())
                .isEqualTo("Hochzeit");
        assertThat(entryOf(after, pia).path("bestState").asString()).isEqualTo("IN_PROGRESS");
        assertThat(giftIds(entryOf(after, pia))).containsExactly(id(piaGift));
        assertThat(entryOf(after, rita).path("bestState").asString()).isEqualTo("READY");
        assertThat(giftIds(entryOf(after, rita))).containsExactlyInAnyOrder(id(ritaGift), id(ritaIdea));
        assertThat(entryOf(after, gina).path("bestState").asString()).isEqualTo("GIVEN");
        assertThat(giftIds(entryOf(after, gina))).containsExactly(id(ginaGiven));
        assertThat(entryOf(after, vera).path("bestState").asString()).isEqualTo("NONE");
        assertEmptyList(entryOf(after, vera).path("gifts"));

        JsonNode idaLine = giftOf(entryOf(after, ida), id(idaIdea));
        assertThat(idaLine.path("title").asString()).isEqualTo("Buch");
        assertThat(idaLine.path("status").asString()).isEqualTo("IDEA");
        assertNullField(idaLine, "occasionName");
    }

    @Test
    @DisplayName("BestState Geburtstag: zählt nur nach dem letzten Geburtstag (10.12.2025); am Geburtstag verschenkt →"
            + " NONE, einen Tag danach → GIVEN; Geschenk für Weihnachten zählt nicht")
    void birthdayGivenStrictlyAfterLastBirthday() {
        String birthday = birthdayId(anna);
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);
        String eva = birthdayPerson(anna, "Eva", 10, 12, 1990);
        createGift(anna, GiftBody.create(max, "Am Tag").givenDate("2025-12-10").occasionId(birthday));
        inProgressGift(anna, max, "Weihnachtsrad", christmasId(anna));
        JsonNode evaGiven = createGift(
                anna, GiftBody.create(eva, "Danach").givenDate("2025-12-11").occasionId(birthday));

        JsonNode maxEntry = null;
        JsonNode evaEntry = null;
        for (JsonNode notification : notifications(anna)) {
            assertThat(notification.path("entries"))
                    .as("bei Geburtstag genau eine Zeile")
                    .hasSize(1);
            String person = entryPersonIds(notification).getFirst();
            if (person.equals(max)) {
                maxEntry = entryOf(notification, max);
            } else if (person.equals(eva)) {
                evaEntry = entryOf(notification, eva);
            }
        }

        assertThat(maxEntry).isNotNull();
        assertThat(maxEntry.path("bestState").asString()).isEqualTo("NONE");
        assertEmptyList(maxEntry.path("gifts"));
        assertThat(evaEntry).isNotNull();
        assertThat(evaEntry.path("bestState").asString()).isEqualTo("GIVEN");
        assertThat(giftIds(evaEntry)).containsExactly(id(evaGiven));
    }
}
