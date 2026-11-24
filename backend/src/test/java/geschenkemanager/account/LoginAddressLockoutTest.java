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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Anmeldung: Anmeldeversuche sind zusätzlich je Client-Adresse begrenzt (QZ-09 „Begrenzung der Anmeldeversuche“;
 * {@code openapi.yaml} login → 429 {@code TOO_MANY_ATTEMPTS} mit {@code Retry-After}). Die Sperre je Benutzername
 * ({@link LoginLockoutTest}) bleibt daneben unverändert.
 *
 * <p>Regel: 20 Fehlversuche (401) innerhalb von 15 Minuten von derselben Adresse, egal mit welchen Benutzernamen → ab
 * dem 21. Versuch 429, bis 15 Minuten nach dem 20. Fehlversuch, auch mit dem richtigen Passwort eines echten Kontos.
 * Gleitendes Fenster wie beim Benutzernamen. Eine erfolgreiche Anmeldung setzt den Zähler der Adresse <b>nicht</b>
 * zurück, sonst könnte ein Angreifer mit eigenem Konto ihn zwischendurch zurücksetzen. Versuche während der Sperre
 * verlängern sie nicht; Eingabefehler (400) und Abweisungen wegen der Sperre eines Benutzernamens (429) zählen nicht.
 *
 * <p>Die Adresse kommt wie am Server aus {@code X-Forwarded-For}, weil die Anwendung hinter Caddy steht und die
 * Verbindung selbst von einer internen Adresse kommt. Stehen dort mehrere Adressen, gilt die rechteste, die keine interne
 * ist (die hat Caddy selbst angehängt; links davon kann der Client Beliebiges eintragen). IPv6-Adressen zählen je
 * /64-Präfix, weil ein Anschluss meist ein ganzes /64 bekommt und daraus beliebig viele Adressen wählen kann. Jeder Test nutzt eine eigene Adresse ({@link ApiClient#newAddress()})
 * und für jeden Fehlversuch einen eigenen zufälligen Benutzernamen, damit die Sperre je Benutzername (5 Fehlversuche)
 * nicht dazwischenkommt und die Zähler im gemeinsamen Anwendungskontext keinen anderen Test stören. Die Zeit kommt aus
 * der {@link TestClock}.
 */
@IntegrationTest
@DisplayName("Anmeldung: Fehlversuchssperre je Client-Adresse")
class LoginAddressLockoutTest extends ApiTestBase {

    static final String WRONG = "falsches-passwort-123";

    /** So viele Fehlversuche von einer Adresse sind innerhalb von 15 Minuten erlaubt. */
    static final int MAX_FAILURES = 20;

    /** Dauer der Sperre in Sekunden (15 Minuten). */
    static final int LOCK_SECONDS = 900;

    /**
     * Fortlaufende Nummer für {@link #newIpv6Network()}: jedes /64 aus dem Dokumentationsbereich 2001:db8::/32 (RFC
     * 3849) nur einmal je JVM, damit sich die Tests nicht gegenseitig sperren.
     */
    private static final AtomicInteger NEXT_IPV6_NETWORK = new AtomicInteger(1);

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("QZ-09: 20 Fehlversuche von derselben Adresse mit verschiedenen Benutzernamen (auch aus verschiedenen"
            + " Browsern) → je 401, der 21. Versuch → 429 TOO_MANY_ATTEMPTS mit Retry-After 900 s")
    void twentyFirstAttemptFromSameAddressIsBlocked() {
        String address = ApiClient.newAddress();
        for (int i = 1; i <= MAX_FAILURES; i++) {
            ApiClient browser = new ApiClient(port).fromAddress(address);
            assertProblem(browser.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }

        ApiResponse blocked = new ApiClient(port).fromAddress(address).login(randomUsername(), WRONG);

        assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        assertRetryAfter(blocked, LOCK_SECONDS);
    }

    @Test
    @DisplayName("QZ-09, Grenzwert: während der Sperre der Adresse auch mit richtigem Passwort eines echten Kontos 429;"
            + " genau 15:00 Minuten nach dem 20. Fehlversuch wieder 200")
    void blockedEvenWithCorrectPasswordUntilExpiry() {
        failTwentyTimes(api);
        Instant twentiethFailure = clock.instant();

        assertProblem(api.login(TestAccounts.ANNA), 429, "TOO_MANY_ATTEMPTS");

        clock.setInstant(twentiethFailure.plus(Duration.ofMinutes(15)).minusSeconds(1));
        assertProblem(api.login(TestAccounts.ANNA), 429, "TOO_MANY_ATTEMPTS");

        clock.setInstant(twentiethFailure.plus(Duration.ofMinutes(15)));
        ApiResponse afterExpiry = api.login(TestAccounts.ANNA);
        assertThat(afterExpiry.status())
                .as("nach Ablauf der Sperre: %s", afterExpiry)
                .isEqualTo(200);
    }

    @Test
    @DisplayName(
            "QZ-09, Grenzwert: Retry-After nennt die restlichen Sekunden der Sperre der Adresse; 14:59 Minuten nach"
                    + " dem 20. Fehlversuch → Retry-After 1 s")
    void retryAfterIsOneSecondJustBeforeExpiry() {
        failTwentyTimes(api);
        Instant twentiethFailure = clock.instant();

        clock.setInstant(twentiethFailure.plus(Duration.ofMinutes(15)).minusSeconds(1));
        ApiResponse blocked = api.login(randomUsername(), WRONG);

        assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        assertRetryAfter(blocked, 1);
    }

    @Test
    @DisplayName("QZ-09: eine erfolgreiche Anmeldung setzt den Zähler der Adresse NICHT zurück (kein Zurücksetzen mit"
            + " eigenem Konto)")
    void successDoesNotResetAddressCounter() {
        for (int i = 0; i < 10; i++) {
            assertProblem(api.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }
        ApiClient ownAccount = new ApiClient(port).fromAddress(api.address());
        assertThat(ownAccount.login(TestAccounts.ANNA).status()).isEqualTo(200);

        for (int i = 0; i < 10; i++) {
            assertProblem(api.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }

        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: Die Sperre gilt nur für diese Adresse; von einer anderen Adresse geht es weiter")
    void lockIsPerAddress() {
        failTwentyTimes(api);
        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");

        ApiClient otherAddress = new ApiClient(port);
        assertThat(otherAddress.address()).isNotEqualTo(api.address());
        assertProblem(otherAddress.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        ApiResponse login = otherAddress.login(TestAccounts.ANNA);
        assertThat(login.status()).as("%s", login).isEqualTo(200);
    }

    @Test
    @DisplayName("QZ-09: Versuche während der Sperre der Adresse verlängern sie nicht")
    void attemptsDuringLockDoNotExtendIt() {
        failTwentyTimes(api);
        Instant twentiethFailure = clock.instant();

        clock.setInstant(twentiethFailure.plus(Duration.ofMinutes(10)));
        for (int i = 0; i < 3; i++) {
            ApiResponse blocked = api.login(randomUsername(), WRONG);
            assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
            assertRetryAfter(blocked, 300);
        }

        clock.setInstant(twentiethFailure.plus(Duration.ofMinutes(15)));
        assertProblem(api.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("QZ-09: Fehlversuche älter als 15 Minuten zählen nicht mehr; gleitendes Fenster – es zählen die"
            + " Fehlversuche der letzten 15 Minuten, nicht ein fester Abschnitt ab dem ersten Fehlversuch")
    void windowSlides() {
        Instant start = clock.instant();
        fail(api, 5);
        clock.setInstant(start.plus(Duration.ofMinutes(10)));
        fail(api, 14);

        // Die 5 vom Anfang sind jetzt älter als 15 Minuten, die 14 von Minute 10 zählen noch.
        clock.setInstant(start.plus(Duration.ofMinutes(16)));
        fail(api, 6);

        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09, Grenzwert: ein Fehlversuch der Adresse, der genau 15:00 Minuten alt ist, zählt nicht mehr")
    void failureExactlyFifteenMinutesOldExpires() {
        fail(api, 1);

        clock.setInstant(clock.instant().plus(Duration.ofMinutes(15)));

        fail(api, MAX_FAILURES);
        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName(
            "QZ-09, Grenzwert: ein Fehlversuch der Adresse, der 14:59 Minuten alt ist, zählt noch (1 + 19 Fehlversuche"
                    + " → danach 429)")
    void failureJustUnderFifteenMinutesOldStillCounts() {
        Instant start = clock.instant();
        fail(api, 1);

        clock.setInstant(start.plus(Duration.ofMinutes(15)).minusSeconds(1));
        fail(api, MAX_FAILURES - 1);

        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: Nach Ablauf der Sperre der Adresse beginnt ihr Zähler bei null: wieder 20 Fehlversuche mit je"
            + " 401, erst der 21. → 429")
    void counterStartsAtZeroAfterLockExpires() {
        failTwentyTimes(api);
        Instant twentiethFailure = clock.instant();
        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");

        clock.setInstant(twentiethFailure.plus(Duration.ofMinutes(15)));
        failTwentyTimes(api);

        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: Eingabefehler (400) zählen nicht als Fehlversuch der Adresse")
    void validationErrorsDoNotCount() {
        fail(api, MAX_FAILURES - 1);
        for (int i = 0; i < 10; i++) {
            ApiResponse invalid = api.post(ApiClient.API + "/auth/login", Map.of("username", randomUsername()));
            assertThat(invalid.status()).as("%s", invalid).isEqualTo(400);
        }

        assertProblem(api.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: Abweisungen wegen der Sperre eines Benutzernamens (429) zählen nicht als Fehlversuch der"
            + " Adresse")
    void usernameLockRejectionsDoNotCount() {
        String lockedUsername = randomUsername();
        for (int i = 0; i < 5; i++) {
            assertProblem(api.login(lockedUsername, WRONG), 401, "BAD_CREDENTIALS");
        }
        for (int i = 0; i < 10; i++) {
            assertProblem(api.login(lockedUsername, WRONG), 429, "TOO_MANY_ATTEMPTS");
        }

        // Bisher 5 Fehlversuche der Adresse; 15 weitere sind noch erlaubt.
        fail(api, MAX_FAILURES - 5);

        assertProblem(api.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    // ---------------------------------------------------------------- Zusammenspiel mit der Sperre je Benutzername

    @Test
    @DisplayName("QZ-09: Von einer gesperrten Adresse abgewiesene Versuche (429) zählen nicht für den Benutzernamen;"
            + " derselbe Name meldet sich danach von einer anderen Adresse mit richtigem Passwort an (200)")
    void rejectionsOfLockedAddressDoNotCountForUsername() {
        Account carla = TestAccounts.CARLA;
        failTwentyTimes(api);

        for (int i = 0; i < 5; i++) {
            assertProblem(api.login(carla.username(), WRONG), 429, "TOO_MANY_ATTEMPTS");
        }

        ApiResponse otherAddress = new ApiClient(port).login(carla);
        assertThat(otherAddress.status()).as("%s", otherAddress).isEqualTo(200);
    }

    @Test
    @DisplayName("QZ-09: Sind Adresse und Benutzername gesperrt, nennt Retry-After die längere Restzeit – hier die des"
            + " Benutzernamens (900 s statt 600 s)")
    void retryAfterIsLongerLockWhenUsernameLockLasts() {
        Instant start = clock.instant();
        failTwentyTimes(api);

        // 5 Minuten später wird der Benutzername von einer anderen Adresse gesperrt; seine Sperre endet 5 Minuten nach
        // der der Adresse.
        clock.setInstant(start.plus(Duration.ofMinutes(5)));
        String username = randomUsername();
        ApiClient otherAddress = new ApiClient(port);
        for (int i = 0; i < 5; i++) {
            assertProblem(otherAddress.login(username, WRONG), 401, "BAD_CREDENTIALS");
        }

        ApiResponse blocked = api.login(username, WRONG);

        assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        assertRetryAfter(blocked, LOCK_SECONDS);
    }

    // Gegenrichtung zum Test davor: schützt vor einer Umsetzung, bei der immer die Sperre des Benutzernamens gewinnt.
    @Test
    @DisplayName("QZ-09: Sind Adresse und Benutzername gesperrt, nennt Retry-After die längere Restzeit – hier die der"
            + " Adresse (900 s statt 600 s)")
    void retryAfterIsLongerLockWhenAddressLockLasts() {
        Instant start = clock.instant();
        String username = randomUsername();
        ApiClient otherAddress = new ApiClient(port);
        for (int i = 0; i < 5; i++) {
            assertProblem(otherAddress.login(username, WRONG), 401, "BAD_CREDENTIALS");
        }

        clock.setInstant(start.plus(Duration.ofMinutes(5)));
        failTwentyTimes(api);

        ApiResponse blocked = api.login(username, WRONG);

        assertProblem(blocked, 429, "TOO_MANY_ATTEMPTS");
        assertRetryAfter(blocked, LOCK_SECONDS);
    }

    // ---------------------------------------------------------------- Adresse aus X-Forwarded-For

    @Test
    @DisplayName("QZ-09: Mehrere Adressen in X-Forwarded-For: es zählt die rechteste (von Caddy angehängt); 20"
            + " Fehlversuche mit wechselnder linker Adresse → der 21. → 429")
    void rightmostForwardedAddressCounts() {
        String connection = ApiClient.newAddress();
        for (int i = 1; i <= MAX_FAILURES; i++) {
            ApiClient spoofing = new ApiClient(port).fromAddress("203.0.113." + i + ", " + connection);
            assertProblem(spoofing.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }

        ApiClient spoofing = new ApiClient(port).fromAddress("203.0.113.99, " + connection);
        assertProblem(spoofing.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09, Gegenprobe: Mehrere Adressen in X-Forwarded-For mit gleicher linker und jeweils neuer rechter"
            + " Adresse → auch der 21. Versuch → 401 (die linke zählt nicht)")
    void leftForwardedAddressDoesNotCount() {
        String spoofed = "203.0.113.200";
        for (int i = 1; i <= MAX_FAILURES + 1; i++) {
            ApiClient client = new ApiClient(port).fromAddress(spoofed + ", " + ApiClient.newAddress());
            assertProblem(client.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }
    }

    /**
     * Ohne {@code X-Forwarded-For} gilt die Adresse der Verbindung selbst (hier 127.0.0.1 bzw. ::1).
     *
     * <p>Diese Adresse teilen sich alle Clients ohne den Header, und die Zähler leben im gemeinsamen Anwendungskontext.
     * Deshalb räumt der Test im {@code finally} über die Uhr auf: Er stellt sie auf das Ende der Sperre und meldet sich
     * dort mit richtigem Passwort an. Dabei vergisst {@link LoginAttempts} abgelaufene Sperren und Fehlversuche, der
     * Eintrag der Adresse verschwindet ganz, und nach dem Zurückstellen der Uhr für den nächsten Test ist nichts mehr
     * übrig; die richtige Anmeldung hinterlässt selbst keinen Fehlversuch. Mit nur wenigen Fehlversuchen ließe sich nicht
     * zeigen, dass die Verbindungsadresse tatsächlich zählt; ohne Aufräumen bliebe sie im Kontext bis 15 Minuten nach
     * {@link TestClock#DEFAULT} gesperrt, also für jeden späteren Test ohne den Header.
     */
    @Test
    @DisplayName(
            "QZ-09: Ohne X-Forwarded-For gilt die Adresse der Verbindung; 20 Fehlversuche ohne den Header → der 21."
                    + " → 429, Clients mit eigener Adresse im Header sind nicht betroffen")
    void connectionAddressCountsWithoutForwardedFor() {
        Instant start = clock.instant();
        try {
            for (int i = 1; i <= MAX_FAILURES; i++) {
                ApiClient direct = new ApiClient(port).withoutForwardedFor();
                assertProblem(direct.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
            }

            ApiClient direct = new ApiClient(port).withoutForwardedFor();
            assertProblem(direct.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
            assertProblem(api.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        } finally {
            clock.setInstant(start.plus(Duration.ofMinutes(15)));
            new ApiClient(port).withoutForwardedFor().login(TestAccounts.ANNA);
        }
    }

    // ---------------------------------------------------------------- IPv6: gezählt je /64

    @Test
    @DisplayName("QZ-09: IPv6 zählt je /64-Präfix; 20 Fehlversuche von wechselnden Adressen desselben /64 → der 21. von"
            + " einer weiteren Adresse daraus → 429")
    void ipv6AddressesOfSameSlash64CountTogether() {
        int network = newIpv6Network();
        for (int i = 1; i <= MAX_FAILURES; i++) {
            ApiClient client = new ApiClient(port).fromAddress(ipv6(network, i));
            assertProblem(client.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }

        ApiClient sameNetwork = new ApiClient(port).fromAddress(ipv6(network, 0xbeef));
        assertProblem(sameNetwork.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: IPv6 – Adressen desselben /64 zählen in jeder Schreibweise gemeinsam (gekürzt, ausgeschrieben"
            + " mit Nullen, Großbuchstaben)")
    void ipv6NotationsOfSameSlash64CountTogether() {
        int network = newIpv6Network();
        for (int i = 1; i <= MAX_FAILURES; i++) {
            String address = switch (i % 3) {
                case 0 -> ipv6(network, i);
                case 1 -> ipv6Full(network, i);
                default -> ipv6(network, i).toUpperCase(Locale.ROOT);
            };
            ApiClient client = new ApiClient(port).fromAddress(address);
            assertProblem(client.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        }

        ApiClient sameNetwork = new ApiClient(port).fromAddress(ipv6Full(network, 0xbeef));
        assertProblem(sameNetwork.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("QZ-09: IPv6 – die Sperre eines /64 betrifft das benachbarte /64 nicht (401, Anmeldung 200)")
    void ipv6OtherSlash64IsNotAffected() {
        int network = newIpv6Network();
        int neighbour = newIpv6Network();
        ApiClient locked = new ApiClient(port).fromAddress(ipv6(network, 1));
        fail(locked, MAX_FAILURES);
        assertProblem(locked.login(randomUsername(), WRONG), 429, "TOO_MANY_ATTEMPTS");

        ApiClient other = new ApiClient(port).fromAddress(ipv6(neighbour, 1));
        assertProblem(other.login(randomUsername(), WRONG), 401, "BAD_CREDENTIALS");
        ApiResponse login = other.login(TestAccounts.ANNA);
        assertThat(login.status()).as("%s", login).isEqualTo(200);
    }

    // ---------------------------------------------------------------- Hilfen

    private void failTwentyTimes(ApiClient client) {
        fail(client, MAX_FAILURES);
    }

    /** {@code count} Fehlversuche von der Adresse dieses Clients, jeder mit einem neuen Benutzernamen; je 401. */
    private static void fail(ApiClient client, int count) {
        for (int i = 1; i <= count; i++) {
            ApiResponse response = client.login(randomUsername(), WRONG);
            assertProblem(response, 401, "BAD_CREDENTIALS");
        }
    }

    /** Die Testuhr steht still; deshalb ist {@code Retry-After} auf die Sekunde bekannt. */
    private static void assertRetryAfter(ApiResponse response, int seconds) {
        String retryAfter = response.header("Retry-After").orElseThrow(() -> new AssertionError("kein Retry-After"));
        assertThat(retryAfter).as("Retry-After als ganze Sekunden").matches("\\d+");
        assertThat(Integer.parseInt(retryAfter)).as("Retry-After").isEqualTo(seconds);
    }

    /** Nummer eines neuen /64 aus 2001:db8::/32; aufeinanderfolgende Aufrufe ergeben benachbarte Netze. */
    private static int newIpv6Network() {
        return NEXT_IPV6_NETWORK.getAndIncrement() & 0xFFFF;
    }

    /** Adresse {@code host} im /64 {@code 2001:db8:0:<network>::/64} in gekürzter Schreibweise, wie Caddy sie sendet. */
    private static String ipv6(int network, int host) {
        return "2001:db8:0:" + Integer.toHexString(network) + "::" + Integer.toHexString(host);
    }

    /** Dieselbe Adresse wie {@link #ipv6(int, int)}, ausgeschrieben mit führenden Nullen. */
    private static String ipv6Full(int network, int host) {
        return String.format("2001:0db8:0000:%04x:0000:0000:0000:%04x", network, host);
    }

    private static String randomUsername() {
        return "unbekannt-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
