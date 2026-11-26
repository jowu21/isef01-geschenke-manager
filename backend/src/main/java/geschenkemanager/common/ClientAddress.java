// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import java.net.Inet6Address;
import java.net.InetAddress;

/**
 * Adresse des Clients als Schlüssel für Zähler je Adresse (Anmeldeversuche, Abrufe der Teilen-Links).
 *
 * <p>Die Adresse selbst liefert {@code request.getRemoteAddr()}. Hinter dem Proxy ist das die Adresse aus
 * {@code X-Forwarded-For} ({@code server.forward-headers-strategy} in {@code application.properties}).
 */
public final class ClientAddress {

    private ClientAddress() {}

    /**
     * Schlüssel, unter dem eine Adresse gezählt wird. IPv4-Adressen bleiben, wie sie sind. Eine IPv6-Adresse wird auf
     * ihr Netz gekürzt (die ersten 64 Bit, z. B. {@code 2001:db8:0:5::/64}), weil ein einzelner Anschluss beliebig
     * viele Adressen aus seinem Netz nutzen kann. Verschiedene Schreibweisen derselben Adresse ergeben denselben
     * Schlüssel. Was sich nicht als Adresse lesen lässt, zählt unverändert.
     */
    public static String key(String address) {
        if (address == null || !address.contains(":")) {
            return String.valueOf(address);
        }
        String literal =
                address.startsWith("[") && address.endsWith("]") ? address.substring(1, address.length() - 1) : address;
        try {
            // liest nur die Schreibweise der Adresse, fragt keinen Namensdienst
            if (!(InetAddress.ofLiteral(literal) instanceof Inet6Address ipv6)) {
                // IPv4-Adresse in IPv6-Schreibweise (::ffff:203.0.113.9)
                return InetAddress.ofLiteral(literal).getHostAddress();
            }
            byte[] bytes = ipv6.getAddress();
            StringBuilder network = new StringBuilder();
            for (int i = 0; i < 8; i += 2) {
                network.append(Integer.toHexString((bytes[i] & 0xff) << 8 | bytes[i + 1] & 0xff))
                        .append(':');
            }
            return network.append(":/64").toString();
        } catch (IllegalArgumentException e) {
            return address;
        }
    }
}
