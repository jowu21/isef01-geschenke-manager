// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Ein {@code Set-Cookie}-Header, zerlegt in Name, Wert und Attribute. Eigene Zerlegung, weil {@code java.net.HttpCookie}
 * Attribute wie {@code SameSite} nicht kennt.
 *
 * @param name Name des Cookies
 * @param value Wert des Cookies
 * @param attributes Attribute, Schlüssel klein geschrieben (z. B. {@code httponly}, {@code samesite}, {@code path});
 *     Attribute ohne Wert (wie {@code HttpOnly}) haben den Wert {@code ""}
 */
public record SetCookie(String name, String value, Map<String, String> attributes) {

    /** Zerlegt einen Header wie {@code GM_SESSION=abc; Path=/; HttpOnly; SameSite=Lax}. */
    public static SetCookie parse(String header) {
        String[] parts = header.split(";");
        String[] nameValue = parts[0].split("=", 2);
        Map<String, String> attributes = new TreeMap<>();
        for (int i = 1; i < parts.length; i++) {
            String[] attribute = parts[i].trim().split("=", 2);
            if (!attribute[0].isEmpty()) {
                attributes.put(attribute[0].toLowerCase(Locale.ROOT), attribute.length > 1 ? attribute[1].trim() : "");
            }
        }
        return new SetCookie(nameValue[0].trim(), nameValue.length > 1 ? nameValue[1].trim() : "", attributes);
    }

    public boolean httpOnly() {
        return attributes.containsKey("httponly");
    }

    public Optional<String> attribute(String name) {
        return Optional.ofNullable(attributes.get(name.toLowerCase(Locale.ROOT)));
    }
}
