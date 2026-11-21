// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Konten: Passwörter werden als Argon2id-Hash gespeichert (QZ-09). Geprüft an der {@link PasswordEncoder}-Bean, die
 * auch der Login verwendet.
 */
@IntegrationTest
@DisplayName("Konten: Passwort-Hash Argon2id")
class PasswordEncoderTest {

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("QZ-09: Hash im Format Argon2id ($argon2id$…)")
    void hashIsArgon2id() {
        assertThat(passwordEncoder.encode("ein-passwort-fuer-den-test")).startsWith("$argon2id$");
    }
}
