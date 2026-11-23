// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.TestClock;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

/**
 * Uhr und Zeitzone: „Heute“ richtet sich nach Wiener Zeit, nicht nach UTC oder der Zeitzone des Rechners
 * ({@code docs/api/README.md}; QZ-17). In Tests ersetzt die {@link TestClock} diese Uhr; die Datumsfälle prüfen die
 * Tests der Endpunkte.
 */
@IntegrationTest
@DisplayName("Grundgerüst: Uhr und Zeitzone Europe/Vienna")
class ClockTest {

    @Autowired
    ApplicationContext context;

    @Test
    @DisplayName("QZ-17: Die Anwendung hat eine eigene Clock-Bean mit Zone Europe/Vienna")
    void applicationClockUsesVienna() {
        List<Clock> applicationClocks = context.getBeansOfType(Clock.class).values().stream()
                .filter(c -> !(c instanceof TestClock))
                .toList();

        assertThat(applicationClocks)
                .as("Clock-Bean der Anwendung (ohne TestClock)")
                .hasSize(1);
        assertThat(applicationClocks.getFirst().getZone()).isEqualTo(ZoneId.of("Europe/Vienna"));
    }
}
