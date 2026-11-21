// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.ApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.SetCookie;
import geschenkemanager.testsupport.TestAccounts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Anmeldung: Jede ändernde Anfrage braucht den Header {@code X-XSRF-TOKEN} mit dem aktuellen Wert des
 * Cookies {@code XSRF-TOKEN}, auch der Login; Login und Logout setzen ein neues Cookie ({@code openapi.yaml},
 * Konventionen und {@code /auth/*}; QZ-09 CSRF-Schutz).
 */
@IntegrationTest
@DisplayName("CSRF-Schutz")
class CsrfTest extends ApiTestBase {

    @Test
    @DisplayName("Vertrag getCsrf: 204 ohne Body, setzt XSRF-TOKEN (nicht HttpOnly, Pfad /)")
    void csrfEndpointSetsReadableCookie() {
        ApiResponse response = api.fetchCsrf();

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        SetCookie cookie = response.setCookie("XSRF-TOKEN").orElseThrow();
        assertThat(cookie.value()).isNotBlank();
        assertThat(cookie.httpOnly()).as("die SPA muss das Cookie lesen können").isFalse();
        assertThat(cookie.attribute("path")).contains("/");
    }

    @Test
    @DisplayName("Vertrag login, QZ-09 (Login-CSRF): Login ohne X-XSRF-TOKEN → 403 CSRF_INVALID")
    void loginWithoutTokenIsForbidden() {
        api.fetchCsrf();
        api.useNoCsrfToken();

        assertProblem(api.login(TestAccounts.ANNA), 403, "CSRF_INVALID");
    }

    @Test
    @DisplayName("Vertrag login, QZ-09: Login mit falschem X-XSRF-TOKEN → 403 CSRF_INVALID")
    void loginWithWrongTokenIsForbidden() {
        api.fetchCsrf();
        api.useCsrfToken("falsches-token");

        assertProblem(api.login(TestAccounts.ANNA), 403, "CSRF_INVALID");
    }

    @Test
    @DisplayName("Vertrag login, QZ-09: Login ganz ohne CSRF-Cookie (nur Header) → 403 CSRF_INVALID")
    void loginWithoutCookieIsForbidden() {
        api.useCsrfToken("selbst-ausgedachtes-token");

        assertProblem(api.login(TestAccounts.ANNA), 403, "CSRF_INVALID");
    }

    @Test
    @DisplayName("Vertrag login: Antwort setzt ein neues XSRF-TOKEN")
    void loginRotatesToken() {
        api.fetchCsrf();
        String before = api.cookie("XSRF-TOKEN").orElseThrow();

        ApiResponse response = api.login(TestAccounts.ANNA);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        String after = response.setCookie("XSRF-TOKEN").orElseThrow().value();
        assertThat(after).isNotBlank().isNotEqualTo(before);
        assertThat(api.cookie("XSRF-TOKEN")).as("Cookie im Client").contains(after);
    }

    @Test
    @DisplayName("Vertrag login, QZ-09: Nach dem Login passt das Token von vorher nicht mehr zum neuen Cookie → 403;"
            + " mit dem neuen Token aus dem Cookie geht die Anfrage durch")
    void oldTokenIsInvalidAfterLogin() {
        api.fetchCsrf();
        String before = api.cookie("XSRF-TOKEN").orElseThrow();
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);

        api.useCsrfToken(before);
        assertProblem(api.logout(), 403, "CSRF_INVALID");

        api.useCsrfCookie();
        assertThat(api.logout().status()).as("Gegenprobe mit neuem Token").isEqualTo(204);
    }

    @Test
    @DisplayName("Vertrag logout: Antwort setzt ein neues XSRF-TOKEN")
    void logoutRotatesToken() {
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        String before = api.cookie("XSRF-TOKEN").orElseThrow();

        ApiResponse response = api.logout();

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        String after = response.setCookie("XSRF-TOKEN").orElseThrow().value();
        assertThat(after).isNotBlank().isNotEqualTo(before);
        assertThat(api.cookie("XSRF-TOKEN")).as("Cookie im Client").contains(after);
    }

    @Test
    @DisplayName("Vertrag logout, QZ-09: Nach dem Abmelden passt das Token von vorher nicht mehr zum neuen Cookie →"
            + " Login damit 403; mit dem neuen Token aus dem Cookie geht der Login durch")
    void oldTokenIsInvalidAfterLogout() {
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        String before = api.cookie("XSRF-TOKEN").orElseThrow();
        assertThat(api.logout().status()).isEqualTo(204);

        api.useCsrfToken(before);
        assertProblem(api.login(TestAccounts.ANNA), 403, "CSRF_INVALID");

        api.useCsrfCookie();
        assertThat(api.login(TestAccounts.ANNA).status())
                .as("Gegenprobe mit neuem Token")
                .isEqualTo(200);
    }

    @Test
    @DisplayName("Vertrag Problem CSRF_INVALID: angemeldet, aber ändernde Anfrage ohne Token → 403")
    void loggedInChangeWithoutTokenIsForbidden() {
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);
        api.useNoCsrfToken();

        assertProblem(api.logout(), 403, "CSRF_INVALID");
    }

    @Test
    @DisplayName("QZ-09: ohne Anmeldung und ohne Token → 403 CSRF_INVALID (CSRF zuerst)")
    void csrfIsCheckedBeforeAuthentication() {
        api.useNoCsrfToken();

        assertProblem(api.logout(), 403, "CSRF_INVALID");
    }
}
