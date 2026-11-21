// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Gemeinsame Grundlage aller Integrationstests.
 *
 * <p>Alle Tests nutzen dieselbe Konfiguration, damit Spring einen Anwendungskontext und damit einen
 * PostgreSQL-Container wiederverwendet. Die Anwendung läuft auf einem zufälligen Port; die Tests rufen sie über echtes
 * HTTP mit {@link ApiClient} auf, so wie der Browser – nur so entstehen echte Cookies (Sitzung {@code GM_SESSION},
 * {@code XSRF-TOKEN} laut {@code openapi.yaml}). Vor jedem Test steht die {@link TestClock} wieder auf dem Standard.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class, TestEndpoints.class})
@ExtendWith(ResetTestClock.class)
public @interface IntegrationTest {}
