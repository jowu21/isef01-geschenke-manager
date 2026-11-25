// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.ShareApiTestBase;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Teilen-Links beim Löschen (ENT-10; Vertrag deletePerson, deleteGift): Ein Link entfällt nur mit den geteilten Ideen,
 * den Personen oder dem Konto. Person löschen löscht jeden Link, in dem sie vorkommt, ganz. Eintrag löschen entfernt
 * ihn aus allen Links; leer gewordene Links werden gelöscht; die Labels bleiben lückenlos (Regel Backend).
 */
@IntegrationTest
@DisplayName("Teilen: Löschen von Personen und Einträgen")
class ShareDeletionTest extends ShareApiTestBase {

    @Test
    @DisplayName("Vertrag deletePerson: jeder Link mit der Person ganz gelöscht (→ 404), auch mit anderen Personen;"
            + " Links ohne sie bleiben unverändert")
    void deletePersonDeletesItsShares() {
        String max = personWithoutBirthday(anna, "Max");
        String eva = personWithoutBirthday(anna, "Eva");
        createIdea(anna, max, "Buch");
        createIdea(anna, eva, "Tee");
        String both = share(anna, max, eva);
        String onlyMax = share(anna, max);
        String onlyEva = share(anna, eva);
        JsonNode evaBefore = publicShareOk(onlyEva);

        assertThat(anna.delete(PERSONS + "/" + max).status()).isEqualTo(204);

        assertProblem(publicShare(both), 404, "NOT_FOUND");
        assertProblem(publicShare(onlyMax), 404, "NOT_FOUND");
        assertThat(publicShareOk(onlyEva)).isEqualTo(evaBefore);
        assertThat(rowsMentioning("share_person", max)).isZero();
    }

    @Test
    @DisplayName("Vertrag deleteGift, Regel Backend: Eintrag verschwindet aus allen Links; Person ohne verbliebene Idee"
            + " fällt weg, Labels lückenlos; leer gewordener Link → 404")
    void deleteGiftRemovesItFromShares() {
        String max = personWithoutBirthday(anna, "Max");
        String eva = personWithoutBirthday(anna, "Eva");
        String otto = personWithoutBirthday(anna, "Otto");
        JsonNode book = createIdea(anna, max, "Buch");
        createIdea(anna, max, "Kerze");
        JsonNode tea = createIdea(anna, eva, "Tee");
        createIdea(anna, otto, "Rad");
        String three = share(anna, max, eva, otto);
        String onlyEva = share(anna, eva);

        assertThat(anna.delete(giftPath(id(tea))).status()).isEqualTo(204);

        JsonNode view = publicShareOk(three);
        assertThat(labels(view)).containsExactly("Person 1", "Person 2");
        assertThat(titlesPerPerson(view)).containsExactly(List.of("Buch", "Kerze"), List.of("Rad"));
        assertProblem(publicShare(onlyEva), 404, "NOT_FOUND");

        anna.delete(giftPath(id(book)));

        assertThat(titlesPerPerson(publicShareOk(three))).containsExactly(List.of("Kerze"), List.of("Rad"));
    }

    @Test
    @DisplayName("ENT-10: Idee umwandeln (später kein IDEA mehr) und dann löschen entfernt sie trotzdem aus dem Link")
    void convertedThenDeletedGiftIsRemoved() {
        String max = personWithoutBirthday(anna, "Max");
        JsonNode book = createIdea(anna, max, "Buch");
        createIdea(anna, max, "Kerze");
        String token = share(anna, max);
        ok(convert(anna, id(book), christmasId(anna)), "umwandeln");

        anna.delete(giftPath(id(book)));

        assertThat(titlesPerPerson(publicShareOk(token))).containsExactly(List.of("Kerze"));
    }
}
