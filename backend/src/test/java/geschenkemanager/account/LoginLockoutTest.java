// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.ApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.TestAccounts;
import geschenkemanager.testsupport.TestAccounts.Account;
import geschenkemanager.testsupport.TestClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Anmeldung: Anmeldeversuche sind je Benutzername begrenzt (QZ-09 „Begrenzung der
 * Anmeldeversuche“; {@code openapi.yaml} login → 429 {@code TOO_MANY_ATTEMPTS} mit {@code Retry-After}).
 *
 * <p>Regel: Fehlversuche 1–5 → 401; ab dem 6. Versuch → 429, bis 15 Minuten nach dem 5. Fehlversuch, auch mit richtigem
 * Passwort. Gezählt werden Fehlversuche der letzten 15 Minuten; eine erfolgreiche Anmeldung setzt den Zähler zurück.
 * Auch unbekannte Benutzernamen werden gesperrt, sonst verriete die Sperre, welche Namen es gibt. Die Zeit kommt aus der
 * {@link TestClock}.
 *
 * <p>Jeder Test nutzt einen eigenen Benutzernamen (zufällig oder {@code carla}/{@code dora}), weil die Sperre im
 * gemeinsamen Anwendungskontext erhalten bleibt.
 */
@IntegrationTest
@DisplayName("Anmeldung: Fehlversuchssperre je Benutzername")
class LoginLockoutTest extends ApiTestBase {

    static final String WRONG = "falsches-passwort-123";

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("QZ-09: 5 Fehlversuche → je 401, der 6. Versuch → 429 TOO_MANY_ATTEMPTS mit"
            + " Retry-After 1–900 s; gilt auch für einen unbekannten Benutzernamen (Sperre verrät keine Namen)")
    void sixthAttemptIsBlocked() {
        String username = randomUsername();
        failFiveTimes(username);

        ApiResponse blocked = api.login(username, WRONG);

        assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        assertRetryAfterBetween(blocked, 1, 900);
    }

    @Test
    @DisplayName("QZ-09, Grenzwert: während der Sperre auch mit richtigem Passwort 429; genau 15:00 Minuten nach dem"
            + " 5. Fehlversuch wieder 200")
    void blockedEvenWithCorrectPasswordUntilExpiry() {
        Account carla = TestAccounts.CARLA;
        failFiveTimes(carla.username());
        Instant fifthFailure = clock.instant();

        assertProblem(api.login(carla), 429, "TOO_MANY_ATTEMPTS");

        clock.setInstant(fifthFailure.plus(Duration.ofMinutes(15)).minusSeconds(1));
        assertProblem(api.login(carla), 429, "TOO_MANY_ATTEMPTS");

        clock.setInstant(fifthFailure.plus(Duration.ofMinutes(15)));
        ApiResponse afterExpiry = api.login(carla);
        assertThat(afterExpiry.status())
                .as("nach Ablauf der Sperre: %s", afterExpiry)
                .isEqualTo(200);
    }

    @Test
    @DisplayName("QZ-09: Retry-After nennt die restlichen Sekunden bis zum Ende der Sperre")
    void retryAfterCountsDown() {
        String username = randomUsername();
        failFiveTimes(username);
        Instant fifthFailure = clock.instant();

        clock.setInstant(fifthFailure.plus(Duration.ofMinutes(10)));
        ApiResponse blocked = api.login(username, WRONG);

        assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        assertRetryAfterBetween(blocked, 299, 300);
    }

    @Test
    @DisplayName("QZ-09: erfolgreiche Anmeldung setzt den Zähler zurück")
    void successResetsCounter() {
        Account dora = TestAccounts.DORA;
        for (int i = 0; i < 4; i++) {
            assertProblem(api.login(dora.username(), WRONG), 401, "BAD_CREDENTIALS");
        }
        assertThat(api.login(dora).status()).isEqualTo(200);

        ApiClient fresh = new ApiClient(port);
        for (int i = 1; i <= 5; i++) {
            assertProblem(fresh.login(dora.username(), WRONG), 401, "BAD_CREDENTIALS");
        }

        // Aufräumen: nach Ablauf der Sperre richtig anmelden, damit der Test wiederholbar bleibt.
        clock.setInstant(clock.instant().plus(Duration.ofMinutes(16)));
        assertThat(new ApiClient(port).login(dora).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("QZ-09: Fehlversuche älter als 15 Minuten zählen nicht mehr (gleitendes Fenster)")
    void oldFailuresExpire() {
        String username = randomUsername();
        for (int i = 0; i < 4; i++) {
            assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
        }

        clock.setInstant(clock.instant().plus(Duration.ofMinutes(16)));

        failFiveTimes(username);
        assertProblem(api.login(username, WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: Die Sperre gilt nur für diesen Benutzernamen; ein anderes Konto kommt hinein")
    void lockIsPerUsername() {
        failFiveTimes(randomUsername());

        ApiResponse other = new ApiClient(port).login(TestAccounts.ANNA);
        assertThat(other.status()).as("%s", other).isEqualTo(200);
    }

    @Test
    @DisplayName("QZ-09, Grenzwert: ein Fehlversuch, der genau 15:00 Minuten alt ist, zählt nicht mehr")
    void failureExactlyFifteenMinutesOldExpires() {
        String username = randomUsername();
        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");

        clock.setInstant(clock.instant().plus(Duration.ofMinutes(15)));
        for (int i = 0; i < 4; i++) {
            assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
        }

        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("QZ-09: gleitendes Fenster – es zählen die Fehlversuche der letzten 15"
            + " Minuten, nicht ein fester Abschnitt ab dem ersten Fehlversuch")
    void windowSlides() {
        String username = randomUsername();
        Instant start = clock.instant();
        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
        clock.setInstant(start.plus(Duration.ofMinutes(10)));
        for (int i = 0; i < 3; i++) {
            assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
        }

        // Der erste Fehlversuch ist jetzt älter als 15 Minuten, die drei von Minute 10 zählen noch.
        clock.setInstant(start.plus(Duration.ofMinutes(16)));
        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");

        assertProblem(api.login(username, WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: Versuche während der Sperre verlängern sie nicht")
    void attemptsDuringLockDoNotExtendIt() {
        String username = randomUsername();
        failFiveTimes(username);
        Instant fifthFailure = clock.instant();

        clock.setInstant(fifthFailure.plus(Duration.ofMinutes(10)));
        for (int i = 0; i < 3; i++) {
            ApiResponse blocked = api.login(username, WRONG);
            assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
            assertRetryAfterBetween(blocked, 299, 300);
        }

        clock.setInstant(fifthFailure.plus(Duration.ofMinutes(15)));
        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("QZ-09: Eingabefehler (400) zählen nicht als Fehlversuch")
    void validationErrorsDoNotCount() {
        String username = randomUsername();
        api.fetchCsrf();
        for (int i = 0; i < 10; i++) {
            ApiResponse invalid = api.post(ApiClient.API + "/auth/login", Map.of("username", username));
            assertThat(invalid.status()).as("%s", invalid).isEqualTo(400);
        }

        assertProblem(api.login(username, WRONG), 401, "BAD_CREDENTIALS");
    }

    // ---------------------------------------------------------------- Hilfen

    private void failFiveTimes(String username) {
        for (int i = 1; i <= 5; i++) {
            ApiResponse response = api.login(username, WRONG);
            assertProblem(response, 401, "BAD_CREDENTIALS");
        }
    }

    private static void assertRetryAfterBetween(ApiResponse response, int min, int max) {
        String retryAfter = response.header("Retry-After").orElseThrow(() -> new AssertionError("kein Retry-After"));
        assertThat(retryAfter).as("Retry-After als ganze Sekunden").matches("\\d+");
        assertThat(Integer.parseInt(retryAfter)).isBetween(min, max);
    }

    private static String randomUsername() {
        return "unbekannt-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
