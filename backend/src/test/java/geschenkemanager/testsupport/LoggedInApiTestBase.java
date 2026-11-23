// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;

/**
 * Wie {@link ApiTestBase}, aber vor jedem Test als {@link TestAccounts#ANNA} angemeldet. Für Tests, die nicht die
 * Anmeldung selbst prüfen; ohne Anmeldung antwortet die API sonst überall mit 401 (R.4: Zugang nur per Login).
 */
public abstract class LoggedInApiTestBase extends ApiTestBase {

    @BeforeEach
    void loginAsAnna() {
        ApiResponse response = api.login(TestAccounts.ANNA);
        assertThat(response.status()).as("Anmeldung vor dem Test: %s", response).isEqualTo(200);
    }
}
