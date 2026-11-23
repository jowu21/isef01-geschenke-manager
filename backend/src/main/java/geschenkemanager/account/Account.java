// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import java.util.UUID;

/**
 * Ein Konto, wie es in der Tabelle {@code account} steht. Der Passwort-Hash verlässt die Anwendung nie; nach außen geht
 * nur {@link AccountResponse}.
 *
 * @param id Kennung des Kontos
 * @param username Benutzername für die Anmeldung
 * @param passwordHash Argon2id-Hash des Passworts
 * @param displayName Anzeigename
 * @param testAccount ob es ein vorbereitetes Testkonto ist (R.4)
 */
public record Account(UUID id, String username, String passwordHash, String displayName, boolean testAccount) {}
