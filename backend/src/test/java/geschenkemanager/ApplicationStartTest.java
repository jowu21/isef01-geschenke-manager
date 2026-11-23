// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Die Anwendung startet gegen PostgreSQL 18 im Container, wie am Server. */
@IntegrationTest
@DisplayName("Grundgerüst: Start der Anwendung")
class ApplicationStartTest {

    @Autowired
    DataSource dataSource;

    @Test
    @DisplayName("Testgrundlage: Anwendung startet und erreicht PostgreSQL 18 im Container")
    void startsAgainstPostgres18() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            assertThat(meta.getDatabaseProductName()).isEqualTo("PostgreSQL");
            assertThat(meta.getDatabaseMajorVersion()).isEqualTo(18);
        }
    }
}
