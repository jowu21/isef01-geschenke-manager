// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import java.time.OffsetDateTime;

/**
 * Antwort auf das Anlegen eines Teilen-Links (Schema {@code Share} in {@code openapi.yaml}).
 *
 * @param path Seiten-Route der SPA mit dem Token, z. B. {@code /geteilt/q3Zk8vT1nY0bR5wL2mXcAg}. Nur hier verlässt
 *     das Token den Server, gespeichert ist nur sein Hash
 * @param createdAt Zeitpunkt des Anlegens (UTC)
 */
public record Share(String path, OffsetDateTime createdAt) {}
