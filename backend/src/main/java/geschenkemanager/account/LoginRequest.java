// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Eingabe für {@code POST /auth/login} (Schema {@code LoginRequest} in {@code openapi.yaml}). Das Passwort hat hier
 * bewusst keine Mindestlänge: Ein zu kurzes oder leeres Passwort ist einfach falsch (401), kein Eingabefehler.
 * Steuerzeichen im Benutzernamen (z. B. das Nullzeichen) sind ein Formatfehler; die Datenbank könnte nach einem
 * solchen Namen gar nicht suchen.
 *
 * @param username Benutzername
 * @param password Passwort
 */
public record LoginRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "[^\\p{Cntrl}]*")
        String username,

        @NotNull @Size(max = 128) String password) {}
