// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL für die Tests in einem Docker-Container (Testcontainers).
 *
 * <p>{@code @ServiceConnection} trägt Adresse, Benutzer und Passwort des Containers selbst in die
 * Datenbank-Einstellungen der Anwendung ein. Hauptversion 18 wie im Betrieb, damit Migrationen und Datenregeln gegen
 * dieselbe Datenbank geprüft werden (QZ-06).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18"));
    }
}
