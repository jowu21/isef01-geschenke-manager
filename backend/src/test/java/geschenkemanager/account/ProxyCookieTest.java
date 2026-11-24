// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.ApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.SetCookie;
import geschenkemanager.testsupport.TestAccounts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Cookies hinter dem Reverse-Proxy Caddy (QZ-09 Schutz der Sitzung): Kommt die Anfrage über HTTPS bei Caddy an (Header
 * {@code X-Forwarded-Proto: https} von einer internen Adresse), tragen {@code GM_SESSION} und {@code XSRF-TOKEN} das
 * Attribut {@code Secure}; der Browser schickt sie dann nie über unverschlüsseltes http. In der lokalen Entwicklung
 * über http (ohne den Header) fehlt {@code Secure}, sonst ginge die Anmeldung dort nicht.
 *
 * <p>Geprüft werden die {@code Set-Cookie}-Header der Antworten.
 */
@IntegrationTest
@DisplayName("Anmeldung: Secure-Cookies hinter dem Reverse-Proxy")
class ProxyCookieTest extends ApiTestBase {

    @Test
    @DisplayName("QZ-09: GET /auth/csrf über HTTPS hinter dem Proxy → XSRF-TOKEN mit Secure")
    void csrfCookieIsSecureViaHttps() {
        ApiResponse response = api.viaHttps().fetchCsrf();

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertSecure(response.setCookie("XSRF-TOKEN").orElseThrow(), true);
    }

    @Test
    @DisplayName("QZ-09: Login über HTTPS hinter dem Proxy → GM_SESSION und neues XSRF-TOKEN mit Secure")
    void loginCookiesAreSecureViaHttps() {
        ApiResponse response = api.viaHttps().login(TestAccounts.ANNA);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertSecure(response.setCookie("GM_SESSION").orElseThrow(), true);
        assertSecure(response.setCookie("XSRF-TOKEN").orElseThrow(), true);
    }

    /**
     * Rauchtest des Testwerkzeugs, keine Anforderung an die Anwendung: Er zeigt, dass {@link
     * geschenkemanager.testsupport.ApiClient#viaHttps()} die Secure-Cookies wie ein Browser über HTTPS zurückschickt.
     * Täte er das nicht, wäre die Sitzung hier schon nach dem Login weg, und die Tests über HTTPS prüften nichts.
     */
    @Test
    @DisplayName("Testwerkzeug (Rauchtest): ApiClient.viaHttps() schickt die Secure-Cookies zurück; die Sitzung trägt"
            + " (GET /account → 200, Logout → 204)")
    void sessionWorksViaHttps() {
        api.viaHttps();
        assertThat(api.login(TestAccounts.ANNA).status()).isEqualTo(200);

        ApiResponse account = api.get(SessionTest.ACCOUNT);
        assertThat(account.status()).as("%s", account).isEqualTo(200);
        ApiResponse logout = api.logout();
        assertThat(logout.status()).as("%s", logout).isEqualTo(204);
    }

    @Test
    @DisplayName("Lokale Entwicklung: GET /auth/csrf über http (ohne X-Forwarded-Proto) → XSRF-TOKEN ohne Secure")
    void csrfCookieIsNotSecureViaHttp() {
        ApiResponse response = api.fetchCsrf();

        assertSecure(response.setCookie("XSRF-TOKEN").orElseThrow(), false);
    }

    @Test
    @DisplayName("Lokale Entwicklung: Login über http (ohne X-Forwarded-Proto) → GM_SESSION und XSRF-TOKEN ohne Secure")
    void loginCookiesAreNotSecureViaHttp() {
        ApiResponse response = api.login(TestAccounts.ANNA);

        assertThat(response.status()).as("%s", response).isEqualTo(200);
        assertSecure(response.setCookie("GM_SESSION").orElseThrow(), false);
        assertSecure(response.setCookie("XSRF-TOKEN").orElseThrow(), false);
    }

    private static void assertSecure(SetCookie cookie, boolean secure) {
        assertThat(cookie.attribute("secure").isPresent())
                .as("Secure an %s", cookie)
                .isEqualTo(secure);
    }
}
