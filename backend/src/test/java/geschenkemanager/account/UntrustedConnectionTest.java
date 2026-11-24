// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.ApiTestBase;
import geschenkemanager.testsupport.ResetTestClock;
import geschenkemanager.testsupport.SetCookie;
import geschenkemanager.testsupport.TestAccounts;
import geschenkemanager.testsupport.TestClock;
import geschenkemanager.testsupport.TestClockConfiguration;
import geschenkemanager.testsupport.TestEndpoints;
import geschenkemanager.testsupport.TestcontainersConfiguration;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Header eines Proxys gelten nur, wenn die Verbindung von einer vertrauten (internen) Adresse kommt (QZ-09): Sonst
 * könnte jeder Client mit {@code X-Forwarded-For} eine beliebige Adresse vortäuschen und so der Sperre je Adresse
 * ausweichen, oder mit {@code X-Forwarded-Proto: https} Secure-Cookies über http erzwingen.
 *
 * <p>Aufbau wie {@link geschenkemanager.testsupport.IntegrationTest}, aber mit
 * {@code server.tomcat.remoteip.internal-proxies} auf eine einzige fremde Adresse (192.0.2.1, Dokumentationsbereich
 * RFC 5737) gesetzt: Die Verbindung der Tests kommt von 127.0.0.1 bzw. ::1, und beide gelten damit <b>nicht</b> als
 * Proxy. Das ist ein eigener Anwendungskontext mit eigener Datenbank und eigenen Zählern; die Sperre je Adresse trifft
 * hier die Verbindungsadresse, die sich alle Tests dieser Klasse teilen.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.tomcat.remoteip.internal-proxies=192[.]0[.]2[.]1")
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class, TestEndpoints.class})
@ExtendWith(ResetTestClock.class)
@DisplayName("Anmeldung: Proxy-Header von einer nicht vertrauten Verbindung werden übergangen")
class UntrustedConnectionTest extends ApiTestBase {

    static final String WRONG = "falsches-passwort-123";

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("QZ-09: X-Forwarded-Proto: https von einer nicht vertrauten Verbindung → XSRF-TOKEN ohne Secure")
    void forwardedProtoIsIgnored() {
        ApiResponse response = api.viaHttps().fetchCsrf();

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        SetCookie cookie = response.setCookie("XSRF-TOKEN").orElseThrow();
        assertThat(cookie.attribute("secure").isPresent())
                .as("Secure an %s", cookie)
                .isFalse();
    }

    /**
     * Jeder Fehlversuch kommt mit einer anderen Adresse in {@code X-Forwarded-For}; zählt trotzdem die Adresse der
     * Verbindung, ist sie nach 20 Fehlversuchen gesperrt.
     *
     * <p>Aufräumen im {@code finally} über die Uhr, damit die Verbindungsadresse für andere Tests dieser Klasse nicht
     * gesperrt bleibt: Am Ende der Sperre meldet sich ein Konto richtig an; dabei vergisst {@link LoginAttempts}
     * abgelaufene Sperren und Fehlversuche, ohne einen neuen zu merken.
     */
    @Test
    @DisplayName(
            "QZ-09: 20 Fehlversuche mit 20 verschiedenen X-Forwarded-For von einer nicht vertrauten Verbindung → der"
                    + " 21. → 429, weil die Adresse der Verbindung zählt")
    void forwardedForIsIgnored() {
        Instant start = clock.instant();
        try {
            for (int i = 1; i <= 20; i++) {
                ApiClient client = new ApiClient(port);
                assertProblem(client.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
            }

            ApiResponse blocked = new ApiClient(port).login(randomUsername(), WRONG);

            assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        } finally {
            clock.setInstant(start.plus(Duration.ofMinutes(15)));
            new ApiClient(port).login(TestAccounts.ANNA);
        }
    }

    private static String randomUsername() {
        return "unbekannt-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
