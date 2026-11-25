// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.ShareApiTestBase;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Begrenzung der öffentlichen Ansicht (Vertrag getPublicShare → 429 {@code RATE_LIMITED} mit {@code Retry-After};
 * Regel Backend): höchstens 60 Abrufe je Minute und Client-Adresse, gleitendes Fenster im Speicher, auch 404 zählt;
 * IPv6 je /64. Die Adresse kommt wie bei der Anmeldung aus {@code X-Forwarded-For}. Abgewiesene Abrufe (429) zählen
 * nicht, sonst verlängerte jeder weitere Versuch die Sperre (wie bei der Anmeldung). Ein Abruf verfällt genau 60 s
 * nach seinem Zeitpunkt.
 *
 * <p>Jeder Test nutzt eigene Adressen ({@link ApiClient#newAddress()} bzw. ein eigenes /64), damit der Zähler im
 * gemeinsamen Anwendungskontext keinen anderen Test stört. Die {@code TestClock} steht still; deshalb ist
 * {@code Retry-After} auf die Sekunde bekannt.
 */
@IntegrationTest
@DisplayName("Teilen: Begrenzung der Abrufe")
class PublicShareRateLimitTest extends ShareApiTestBase {

    static final int LIMIT = 60;

    /** Fortlaufende Nummer je /64 aus 2001:db8:6::/48 (Dokumentationsbereich), nur in dieser Klasse genutzt. */
    private static final AtomicInteger NEXT_IPV6_NETWORK = new AtomicInteger(1);

    private String token;

    @BeforeEach
    void shareOneIdea() {
        String max = personWithoutBirthday(anna, "Max");
        createIdea(anna, max, "Buch");
        token = share(anna, max);
    }

    @Test
    @DisplayName("Regel Backend: 30 Abrufe mit falschem Token (404) und 30 mit richtigem (200) von einer Adresse → der"
            + " 61. → 429 RATE_LIMITED, Retry-After 60, mit den Datenschutz-Headern; andere Adresse → 200")
    void sixtyFirstRequestIsLimited() {
        ApiClient client = new ApiClient(port);
        for (int i = 0; i < LIMIT / 2; i++) {
            assertProblem(client.get(PUBLIC_SHARES + "/AAAAAAAAAAAAAAAAAAAAAA"), 404, "NOT_FOUND");
        }
        for (int i = 0; i < LIMIT / 2; i++) {
            assertThat(client.get(PUBLIC_SHARES + "/" + token).status()).isEqualTo(200);
        }

        ApiResponse limited = client.get(PUBLIC_SHARES + "/" + token);

        assertProblem(limited, 429, "RATE_LIMITED");
        assertRetryAfter(limited, 60);
        assertPrivacyHeaders(limited);
        assertThat(publicShare(token).status()).as("andere Adresse").isEqualTo(200);
    }

    @Test
    @DisplayName("Regel Backend, gleitendes Fenster: 30 Abrufe bei t, 30 bei t+30 s; t+59 s → 429, Retry-After 1;"
            + " t+60 s → die ersten 30 sind verfallen, 30 Abrufe gehen, der 31. → 429, Retry-After 30")
    void slidingWindow() {
        ApiClient client = new ApiClient(port);
        Instant start = clock.instant();
        fetch(client, LIMIT / 2);
        clock.setInstant(start.plusSeconds(30));
        fetch(client, LIMIT / 2);

        clock.setInstant(start.plusSeconds(59));
        ApiResponse stillLimited = client.get(PUBLIC_SHARES + "/" + token);
        assertProblem(stillLimited, 429, "RATE_LIMITED");
        assertRetryAfter(stillLimited, 1);

        clock.setInstant(start.plusSeconds(60));
        fetch(client, LIMIT / 2);
        ApiResponse limitedAgain = client.get(PUBLIC_SHARES + "/" + token);
        assertProblem(limitedAgain, 429, "RATE_LIMITED");
        assertRetryAfter(limitedAgain, 30);
    }

    @Test
    @DisplayName("Regel Backend: IPv6 zählt je /64 – 60 Abrufe von wechselnden Adressen eines /64, der 61. von einer"
            + " weiteren daraus → 429; das benachbarte /64 → 200")
    void ipv6CountsPerSlash64() {
        int network = NEXT_IPV6_NETWORK.getAndIncrement();
        int neighbour = NEXT_IPV6_NETWORK.getAndIncrement();
        for (int host = 1; host <= LIMIT; host++) {
            ApiClient client = new ApiClient(port).fromAddress(ipv6(network, host));
            assertThat(client.get(PUBLIC_SHARES + "/" + token).status()).isEqualTo(200);
        }

        ApiClient sameNetwork = new ApiClient(port).fromAddress(ipv6(network, 0xbeef));
        assertProblem(sameNetwork.get(PUBLIC_SHARES + "/" + token), 429, "RATE_LIMITED");

        ApiClient other = new ApiClient(port).fromAddress(ipv6(neighbour, 1));
        assertThat(other.get(PUBLIC_SHARES + "/" + token).status()).isEqualTo(200);
    }

    /** {@code count} Abrufe mit richtigem Token, je 200. */
    private void fetch(ApiClient client, int count) {
        for (int i = 0; i < count; i++) {
            ApiResponse response = client.get(PUBLIC_SHARES + "/" + token);
            assertThat(response.status()).as("%s", response).isEqualTo(200);
        }
    }

    private static void assertRetryAfter(ApiResponse response, int seconds) {
        String retryAfter = response.header("Retry-After").orElseThrow(() -> new AssertionError("kein Retry-After"));
        assertThat(retryAfter).as("Retry-After als ganze Sekunden").matches("\\d+");
        assertThat(Integer.parseInt(retryAfter)).as("Retry-After").isEqualTo(seconds);
    }

    /** Adresse {@code host} im /64 {@code 2001:db8:6:<network>::/64} in gekürzter Schreibweise. */
    private static String ipv6(int network, int host) {
        return "2001:db8:6:" + Integer.toHexString(network) + "::" + Integer.toHexString(host);
    }
}
