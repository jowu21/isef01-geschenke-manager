// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.ShareApiTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Regressionstest zur öffentlichen Ansicht (Vertrag getPublicShare, QZ-10): Header und Begrenzung der Abrufe gelten
 * auch dann, wenn die Adresse Zeichen in Prozent-Kodierung enthält ({@code publi%63} ist {@code public}). Der Server
 * dekodiert die Adresse, bevor er den Endpunkt sucht. Die Prüfung „liegt unter {@code /public}“ muss deshalb
 * ebenfalls die dekodierte Adresse ansehen, sonst ließen sich Header und Begrenzung mit einem kodierten Buchstaben
 * umgehen.
 */
@IntegrationTest
@DisplayName("Teilen: öffentliche Ansicht mit kodierter Adresse")
class PublicShareEncodedPathTest extends ShareApiTestBase {

    static final int LIMIT = 60;

    private String token;

    @BeforeEach
    void shareOneIdea() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");
        token = share(anna, max);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/publi%63/shares/", "/%70ublic/shares/", "/public/%73hares/"})
    @DisplayName("QZ-10: Abruf mit kodiertem Buchstaben in der Adresse → 200 mit no-store, no-referrer, noindex")
    void encodedPathHasPrivacyHeaders(String path) {
        ApiResponse response = new ApiClient(port).get(ApiClient.API + path + token);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertPrivacyHeaders(response);
    }

    @Test
    @DisplayName("Begrenzung: 60 Abrufe über publi%63 von einer Adresse → der 61. → 429 RATE_LIMITED mit Retry-After"
            + " und den drei Headern; kodierte und unkodierte Adresse zählen zusammen")
    void encodedPathIsRateLimited() {
        ApiClient client = new ApiClient(port);
        String encoded = ApiClient.API + "/publi%63/shares/" + token;
        for (int i = 0; i < LIMIT; i++) {
            assertThat(client.get(encoded).status()).as("Abruf %s", i + 1).isEqualTo(200);
        }

        ApiResponse limited = client.get(encoded);

        assertProblem(limited, 429, "RATE_LIMITED");
        assertThat(limited.header("Retry-After"))
                .as("Retry-After in %s", limited)
                .isPresent();
        assertPrivacyHeaders(limited);
        assertProblem(client.get(PUBLIC_SHARES + "/" + token), 429, "RATE_LIMITED");
    }
}
