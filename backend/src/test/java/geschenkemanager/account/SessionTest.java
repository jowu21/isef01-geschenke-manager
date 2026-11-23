// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.account.LoginTest.assertAccount;
import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.ApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.SetCookie;
import geschenkemanager.testsupport.TestAccounts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Anmeldung: Sitzung über das Cookie {@code GM_SESSION} ({@code securitySchemes} in
 * {@code openapi.yaml}), {@code GET /account}, {@code POST /auth/logout}; Zugang nur mit Anmeldung, jedes Konto sieht
 * nur sich selbst (R.4, QZ-08, QZ-09).
 */
@IntegrationTest
@DisplayName("Anmeldung: Sitzung, Konto, Abmelden")
class SessionTest extends ApiTestBase {

    static final String ACCOUNT = ApiClient.API + "/account";

    // ---------------------------------------------------------------- ohne Anmeldung

    @Test
    @DisplayName("Vertrag getAccount: ohne Anmeldung → 401 NOT_AUTHENTICATED")
    void accountWithoutLoginIsUnauthorized() {
        assertProblem(api.get(ACCOUNT), 401, "NOT_AUTHENTICATED");
    }

    @Test
    @DisplayName("R.4: ohne Anmeldung auch bei unbekannter Adresse 401, nicht 404 (verrät keine Adressen)")
    void unknownPathWithoutLoginIsUnauthorized() {
        assertProblem(api.get(ApiClient.API + "/gibt-es-nicht"), 401, "NOT_AUTHENTICATED");
    }

    // ---------------------------------------------------------------- angemeldet

    @Test
    @DisplayName("Vertrag getAccount, R.4, QZ-08: zwei Konten gleichzeitig – jedes bekommt 200 mit dem eigenen Konto")
    void twoAccountsSeeOnlyThemselves() {
        ApiClient anna = api;
        ApiClient bert = new ApiClient(port);
        assertThat(anna.login(TestAccounts.ANNA).status()).isEqualTo(200);
        assertThat(bert.login(TestAccounts.BERT).status()).isEqualTo(200);

        ApiResponse annasAccount = anna.get(ACCOUNT);
        assertThat(annasAccount.status()).as("%s", annasAccount).isEqualTo(200);
        assertAccount(annasAccount.json(), TestAccounts.ANNA);
        assertAccount(bert.get(ACCOUNT).json(), TestAccounts.BERT);
    }

    @Test
    @DisplayName("Vertrag securitySchemes, QZ-09: Login setzt GM_SESSION mit HttpOnly und SameSite=Lax")
    void sessionCookieAttributes() {
        ApiResponse response = api.login(TestAccounts.ANNA);

        SetCookie session = response.setCookie("GM_SESSION").orElseThrow();
        assertThat(session.value()).isNotBlank();
        assertThat(session.httpOnly()).as("HttpOnly").isTrue();
        assertThat(session.attribute("samesite")).map(String::toLowerCase).contains("lax");
    }

    @Test
    @DisplayName("Vertrag securitySchemes: Die Sitzung heißt GM_SESSION, kein JSESSIONID")
    void noDefaultSessionCookie() {
        ApiResponse response = api.login(TestAccounts.ANNA);

        assertThat(response.setCookies()).extracting(SetCookie::name).doesNotContain("JSESSIONID");
        assertThat(api.cookie("JSESSIONID")).isEmpty();
    }

    @Test
    @DisplayName("QZ-09, Gegenprobe: das Sitzungs-Cookie gilt auch in einem zweiten Client")
    void copiedSessionCookieWorks() {
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        ApiClient other = new ApiClient(port);
        other.setCookie("GM_SESSION", api.cookie("GM_SESSION").orElseThrow());

        assertThat(other.get(ACCOUNT).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Vertrag login, QZ-09: Login wechselt die Session-ID; die alte Sitzung ist danach ungültig")
    void loginChangesSessionId() {
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        String first = api.cookie("GM_SESSION").orElseThrow();

        assertThat(api.login(TestAccounts.BERT).status()).isEqualTo(200);
        String second = api.cookie("GM_SESSION").orElseThrow();

        assertThat(second).isNotEqualTo(first);
        assertAccount(api.get(ACCOUNT).json(), TestAccounts.BERT);
        ApiClient withOldSession = new ApiClient(port);
        withOldSession.setCookie("GM_SESSION", first);
        assertProblem(withOldSession.get(ACCOUNT), 401, "NOT_AUTHENTICATED");
    }

    // ---------------------------------------------------------------- Abmelden

    @Test
    @DisplayName("Vertrag logout, R.7, QZ-09: 204, danach nicht mehr angemeldet, auch nicht mit einer kopierten"
            + " Session-ID")
    void sessionIsInvalidAfterLogout() {
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        String session = api.cookie("GM_SESSION").orElseThrow();

        ApiResponse response = api.logout();

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertProblem(api.get(ACCOUNT), 401, "NOT_AUTHENTICATED");

        ApiClient withOldSession = new ApiClient(port);
        withOldSession.setCookie("GM_SESSION", session);
        assertProblem(withOldSession.get(ACCOUNT), 401, "NOT_AUTHENTICATED");
    }

    @Test
    @DisplayName(
            "R.7, Vertrag logout: Abmelden betrifft nur diese Sitzung, nicht die Sitzung desselben Kontos anderswo")
    void logoutKeepsOtherSessions() {
        ApiClient other = new ApiClient(port);
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        assertThat(other.login(TestAccounts.ANNA).status()).isEqualTo(200);

        assertThat(api.logout().status()).isEqualTo(204);

        assertThat(other.get(ACCOUNT).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("R.4, Vertrag logout: ohne Anmeldung (mit gültigem Token) → 401 NOT_AUTHENTICATED")
    void logoutWithoutLogin() {
        api.fetchCsrf();

        assertProblem(api.logout(), 401, "NOT_AUTHENTICATED");
    }
}
