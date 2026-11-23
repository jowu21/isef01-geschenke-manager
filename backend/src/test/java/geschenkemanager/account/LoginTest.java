// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.ApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.TestAccounts;
import geschenkemanager.testsupport.TestAccounts.Account;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

/**
 * Anmeldung: {@code POST /auth/login} nach {@code openapi.yaml} (R.4 Test-Accounts mit Login/Passwort; QZ-09).
 * Unbekannter Benutzer und falsches Passwort antworten gleich, damit sich nicht herausfinden lässt, welche Benutzernamen
 * es gibt.
 *
 * <p>Fehlversuche mit einem bestehenden Konto nutzen nur {@code emil}; nach jedem Test meldet sich {@code emil} einmal
 * richtig an. Das setzt den Zähler der Fehlversuchssperre zurück, damit sie hier nie greift und {@code anna}/{@code bert}
 * für die übrigen Tests frei bleiben.
 */
@IntegrationTest
@DisplayName("Anmeldung: Login")
class LoginTest extends ApiTestBase {

    static final String LOGIN = ApiClient.API + "/auth/login";

    static final String WRONG = "falsches-passwort-123";

    @AfterEach
    void resetFailedAttemptsOfEmil() {
        ApiResponse response = new ApiClient(port).login(TestAccounts.EMIL);
        assertThat(response.status()).as("emil nach dem Test: %s", response).isEqualTo(200);
    }

    // ---------------------------------------------------------------- Erfolg

    @Test
    @DisplayName(
            "R.4, Vertrag login: richtiges Passwort → 200 application/json mit Konto (username, displayName, testAccount)")
    void loginReturnsAccount() {
        ApiResponse response = api.login(TestAccounts.ANNA);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        MediaType mediaType =
                MediaType.parseMediaType(response.header("Content-Type").orElseThrow());
        assertThat(mediaType.isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();
        assertAccount(response.json(), TestAccounts.ANNA);
    }

    @Test
    @DisplayName("R.4, Vertrag Account: testAccount ist false bei einem Konto, das kein Testkonto ist")
    void loginOfNonTestAccount() {
        ApiResponse response = api.login(TestAccounts.EMIL);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertAccount(response.json(), TestAccounts.EMIL);
    }

    // ---------------------------------------------------------------- falsche Zugangsdaten

    @Test
    @DisplayName(
            "R.4, QZ-09, Vertrag login BAD_CREDENTIALS: unbekannter Benutzer und falsches Passwort → beide 401, gleicher"
                    + " Status, Content-Type und Body")
    void unknownUserAndWrongPasswordLookTheSame() {
        ApiResponse wrongPassword = api.login(TestAccounts.EMIL.username(), WRONG);
        ApiResponse unknownUser = new ApiClient(port).login("niemand-sonst", WRONG);

        assertProblem(wrongPassword, 401, "BAD_CREDENTIALS");

        assertThat(unknownUser.status()).isEqualTo(wrongPassword.status());
        assertThat(unknownUser.header("Content-Type")).isEqualTo(wrongPassword.header("Content-Type"));
        assertThat(unknownUser.header("Retry-After")).isEqualTo(wrongPassword.header("Retry-After"));
        assertThat(unknownUser.json()).isEqualTo(wrongPassword.json());
    }

    @Test
    @DisplayName("QZ-09: Benutzername mit anderer Groß-/Kleinschreibung → 401 BAD_CREDENTIALS")
    void usernameIsCaseSensitive() {
        assertProblem(api.login("Emil", TestAccounts.EMIL.password()), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("QZ-09: Benutzername mit Leerzeichen am Ende (\"emil \") → 401, wird nicht" + " getrimmt")
    void usernameIsNotTrimmed() {
        assertProblem(api.login("emil ", TestAccounts.EMIL.password()), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("QZ-09: leeres Passwort → 401 BAD_CREDENTIALS, kein Eingabefehler")
    void emptyPasswordIsBadCredentials() {
        assertProblem(api.login(TestAccounts.EMIL.username(), ""), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("Vertrag LoginRequest, Grenzwert: falsches Passwort mit genau 128 Zeichen → 401, kein Eingabefehler")
    void passwordOfMaxLengthIsChecked() {
        assertProblem(api.login(TestAccounts.EMIL.username(), "x".repeat(128)), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("Vertrag LoginRequest, Grenzwert: Benutzername mit genau 64 Zeichen → 401, kein Eingabefehler")
    void usernameOfMaxLengthIsChecked() {
        assertProblem(api.login("u".repeat(64), WRONG), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("R.4: Nach einem fehlgeschlagenen Login ist man nicht angemeldet")
    void failedLoginDoesNotAuthenticate() {
        api.login(TestAccounts.EMIL.username(), WRONG);

        assertProblem(api.get(ApiClient.API + "/account"), 401, "NOT_AUTHENTICATED");
    }

    // ---------------------------------------------------------------- Eingabefehler

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "{\"password\": \"x\"}",
                "{\"username\": null, \"password\": \"x\"}",
                "{\"username\": \"\", \"password\": \"x\"}",
                "{\"username\": \"   \", \"password\": \"x\"}"
            })
    @DisplayName("Vertrag Problem REQUIRED: username fehlt, ist null, leer oder nur Leerzeichen → 400")
    void usernameRequired(String body) {
        assertFieldError(postLogin(body), "username", "REQUIRED");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"{\"username\": \"emil\"}", "{\"username\": \"emil\", \"password\": null}"})
    @DisplayName("Vertrag Problem REQUIRED: password fehlt oder ist null → 400")
    void passwordRequired(String body) {
        assertFieldError(postLogin(body), "password", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED: username als Zahl (123) → 400 an username")
    void usernameAsNumber() {
        assertFieldError(postLogin("{\"username\": 123, \"password\": \"x\"}"), "username", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: kaputtes JSON am Login → 400")
    void brokenJson() {
        api.fetchCsrf();

        assertProblem(api.raw("POST", LOGIN, "application/json", "{\"username\": \"emil\""), 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Vertrag LoginRequest maxLength 64: username mit 65 Zeichen → 400 TOO_LONG")
    void usernameTooLong() {
        assertFieldError(postLogin(Map.of("username", "u".repeat(65), "password", "x")), "username", "TOO_LONG");
    }

    @Test
    @DisplayName("Vertrag LoginRequest maxLength 128: password mit 129 Zeichen → 400 TOO_LONG")
    void passwordTooLong() {
        assertFieldError(postLogin(Map.of("username", "emil", "password", "x".repeat(129))), "password", "TOO_LONG");
    }

    @Test
    @DisplayName("QZ-09: Steuerzeichen (Nullzeichen) im Benutzernamen → 400 MALFORMED, kein Fehler im Server")
    void controlCharacterInUsername() {
        assertFieldError(postLogin(Map.of("username", "emil\u0000", "password", "x")), "username", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED_REQUEST: Body über 64 KB am Login (Passwort mit 70 000 Zeichen) → 400,"
            + " nicht VALIDATION_FAILED")
    void bodyTooLarge() {
        assertProblem(postLogin(Map.of("username", "emil", "password", "x".repeat(70_000))), 400, "MALFORMED_REQUEST");
    }

    // ---------------------------------------------------------------- Hilfen

    private ApiResponse postLogin(Object body) {
        api.fetchCsrf();
        return api.post(LOGIN, body);
    }

    static void assertAccount(tools.jackson.databind.JsonNode json, Account account) {
        assertThat(json.path("username").asString()).isEqualTo(account.username());
        assertThat(json.path("displayName").asString()).isEqualTo(account.displayName());
        assertThat(json.path("testAccount").isBoolean()).isTrue();
        assertThat(json.path("testAccount").asBoolean()).isEqualTo(account.testAccount());
        assertThat(json.has("password")).as("kein Passwort in der Antwort").isFalse();
        assertThat(json.toString()).as("kein Passwort-Hash in der Antwort").doesNotContain("$argon2");
    }
}
