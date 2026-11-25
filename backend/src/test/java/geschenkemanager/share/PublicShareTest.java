// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.ShareApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Öffentliche Ansicht eines Teilen-Links (E10.2, ENT-08, ENT-10, QZ-10; Vertrag getPublicShare): ohne Anmeldung und
 * ohne CSRF-Cookie lesbar, Token aus 22 Zeichen (≥ 128 Bit), Header gegen Zwischenspeichern, Weitergabe der Adresse
 * und Aufnahme in Suchmaschinen. Unter {@code /public} ist ein falsches Token 404, nicht 401 (Regel Backend, Ausnahme
 * zu „ohne Anmeldung überall 401“).
 */
@IntegrationTest
@DisplayName("Teilen: öffentliche Ansicht")
class PublicShareTest extends ShareApiTestBase {

    @Test
    @DisplayName("E10.2, ENT-10: frischer Browser ohne Cookies → 200 mit no-store, no-referrer, noindex; zwei Links"
            + " derselben Person haben verschiedene Tokens aus 22 Zeichen")
    void readableWithoutLogin() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");
        String first = share(anna, max);
        String second = share(anna, max);

        ApiResponse response = new ApiClient(port).get(PUBLIC_SHARES + "/" + first);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertPrivacyHeaders(response);
        assertThat(second).isNotEqualTo(first).matches("[A-Za-z0-9_-]{22}");
        assertThat(publicShareOk(second)).isEqualTo(response.json());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"unbekannt", "21 Zeichen", "23 Zeichen", "Sonderzeichen", "Groß/klein vertauscht", "Pfad"})
    @DisplayName("Regel Backend, Vertrag getPublicShare: ohne Anmeldung falsches Token oder unbekannte Adresse unter"
            + " /public → 404 NOT_FOUND (nicht 401), mit denselben Headern")
    void wrongTokenIsNotFound(String variant) {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");
        String token = share(anna, max);
        String path = switch (variant) {
            case "unbekannt" -> PUBLIC_SHARES + "/AAAAAAAAAAAAAAAAAAAAAA";
            case "21 Zeichen" -> PUBLIC_SHARES + "/" + token.substring(1);
            case "23 Zeichen" -> PUBLIC_SHARES + "/" + token + "A";
            case "Sonderzeichen" -> PUBLIC_SHARES + "/" + token.substring(1) + "!";
            case "Groß/klein vertauscht" -> PUBLIC_SHARES + "/" + flipCaseOfFirstLetter(token);
            case "Pfad" -> ApiClient.API + "/public/unbekannt";
            default -> throw new IllegalArgumentException(variant);
        };

        ApiResponse response = new ApiClient(port).get(path);

        assertProblem(response, 404, "NOT_FOUND");
        assertPrivacyHeaders(response);
    }

    /** Das Token mit vertauschter Groß-/Kleinschreibung des ersten Buchstabens; das Token hat fast sicher einen. */
    private static String flipCaseOfFirstLetter(String token) {
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isLetter(c)) {
                char flipped = Character.isUpperCase(c) ? Character.toLowerCase(c) : Character.toUpperCase(c);
                return token.substring(0, i) + flipped + token.substring(i + 1);
            }
        }
        throw new IllegalStateException("Token ohne Buchstaben: " + token);
    }
}
