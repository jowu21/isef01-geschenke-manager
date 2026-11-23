// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;

/**
 * Gemeinsamer Anfang der API-Tests: Port der laufenden Anwendung und vor jedem Test ein frischer {@link ApiClient}
 * („neuer Browser“ ohne Cookies). Unterklassen tragen selbst {@link IntegrationTest}.
 */
public abstract class ApiTestBase {

    @Value("${local.server.port}")
    protected int port;

    protected ApiClient api;

    @BeforeEach
    void newApiClient() {
        api = new ApiClient(port);
    }
}
