// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import java.io.Serializable;
import java.util.UUID;

/**
 * Wer angemeldet ist. Dieses Objekt liegt nach dem Login in der Sitzung; Controller bekommen es über
 * {@code @AuthenticationPrincipal} und lesen damit nur die Daten des eigenen Kontos (QZ-08).
 *
 * @param accountId Kennung des angemeldeten Kontos
 */
public record AccountPrincipal(UUID accountId) implements Serializable {}
