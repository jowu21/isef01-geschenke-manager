// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Stellt die {@link TestClock} als bevorzugte {@code Clock}-Bean bereit. Die Anwendung bekommt damit überall, wo sie
 * eine {@code Clock} einspritzen lässt, die Testuhr statt ihrer eigenen.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfiguration {

    @Bean
    @Primary
    TestClock testClock() {
        return new TestClock();
    }
}
