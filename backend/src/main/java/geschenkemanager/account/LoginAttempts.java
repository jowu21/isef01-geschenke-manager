// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Begrenzt die Anmeldeversuche je Benutzername und je Adresse des Clients (QZ-09).
 *
 * <p>Je Benutzername: Gezählt werden die Fehlversuche der letzten 15 Minuten. Mit dem fünften ist der Benutzername
 * gesperrt, bis 15 Minuten nach diesem fünften Fehlversuch vergangen sind; so lange wird auch das richtige Passwort
 * abgewiesen. Das gilt ebenso für Namen, die es nicht gibt, sonst würde die Sperre verraten, welche Konten existieren.
 * Eine erfolgreiche Anmeldung setzt diesen Zähler zurück.
 *
 * <p>Je Adresse: dieselbe Regel mit 20 Fehlversuchen, egal mit welchen Benutzernamen. Sie bremst jemanden, der viele
 * Benutzernamen durchprobiert und dabei je Name unter fünf Versuchen bleibt. Eine erfolgreiche Anmeldung setzt diesen
 * Zähler nicht zurück, sonst könnte ein Angreifer ihn mit einem eigenen Konto zwischendurch löschen. IPv6-Adressen
 * zählen je Netz (die ersten 64 Bit), weil ein einzelner Anschluss beliebig viele Adressen aus seinem Netz nutzen kann.
 *
 * <p>Die Zähler liegen im Arbeitsspeicher: Nach einem Neustart der Anwendung beginnen sie von vorn.
 */
@Component
public class LoginAttempts {

    static final int MAX_FAILURES = 5;
    static final int MAX_FAILURES_PER_ADDRESS = 20;
    static final Duration WINDOW = Duration.ofMinutes(15);

    /**
     * So viele Anmeldungen werden höchstens gleichzeitig geprüft. Jede Prüfung rechnet einen Argon2id-Hash und braucht
     * dafür viel Speicher; die Obergrenze schützt den Server vor einer Flut von Anmeldeversuchen.
     */
    private static final int PARALLEL_CHECKS = 16;

    private final Clock clock;
    private final Counter byUsername = new Counter(MAX_FAILURES);
    private final Counter byAddress = new Counter(MAX_FAILURES_PER_ADDRESS);
    private final Object[] turns = new Object[PARALLEL_CHECKS];

    LoginAttempts(Clock clock) {
        this.clock = clock;
        for (int i = 0; i < turns.length; i++) {
            turns[i] = new Object();
        }
    }

    /**
     * Führt einen Anmeldeversuch so aus, dass Versuche für denselben Benutzernamen nacheinander laufen. Ohne das kämen
     * viele gleichzeitige Versuche alle an der Sperre vorbei, bevor der erste als Fehlversuch gezählt ist.
     *
     * <p>Jeder Benutzername gehört über seinen Hashwert fest zu einer von {@value #PARALLEL_CHECKS} Reihen; wer in
     * derselben Reihe steht, wartet aufeinander. Versuche von einer Adresse mit verschiedenen Benutzernamen können
     * gleichzeitig laufen; nach dem 20. Fehlversuch können deshalb noch bis zu 15 Versuche zu Ende
     * laufen, die die Prüfung der Sperre schon hinter sich hatten.
     */
    public <T> T oneAtATime(String username, Supplier<T> attempt) {
        synchronized (turns[Math.floorMod(username.hashCode(), turns.length)]) {
            return attempt.get();
        }
    }

    /**
     * Restliche Sekunden der Sperre (mindestens 1); leer, wenn weder die Adresse noch der Benutzername gesperrt ist.
     * Sind beide gesperrt, zählt die Sperre, die länger dauert.
     */
    public synchronized OptionalLong secondsLocked(String username, String address) {
        Instant now = clock.instant();
        forgetExpired(now);
        OptionalLong addressLocked = byAddress.secondsLocked(addressKey(address), now);
        OptionalLong usernameLocked = byUsername.secondsLocked(username, now);
        if (addressLocked.isPresent() && usernameLocked.isPresent()) {
            return OptionalLong.of(Math.max(addressLocked.getAsLong(), usernameLocked.getAsLong()));
        }
        return addressLocked.isPresent() ? addressLocked : usernameLocked;
    }

    /**
     * Merkt einen Fehlversuch für Benutzername und Adresse; der fünfte je Benutzername und der zwanzigste je Adresse
     * innerhalb von 15 Minuten sperren.
     */
    public synchronized void failed(String username, String address) {
        Instant now = clock.instant();
        forgetExpired(now);
        byUsername.failed(username, now);
        byAddress.failed(addressKey(address), now);
    }

    /** Eine erfolgreiche Anmeldung setzt den Zähler des Benutzernamens zurück, den der Adresse nicht. */
    public synchronized void succeeded(String username) {
        byUsername.forget(username);
        forgetExpired(clock.instant());
    }

    /**
     * Vergisst Fehlversuche, die älter als 15 Minuten sind, und abgelaufene Sperren. Das geschieht bei jedem
     * Anmeldeversuch, damit die Listen nicht mit beliebig vielen erfundenen Benutzernamen oder Adressen wachsen.
     */
    private void forgetExpired(Instant now) {
        byUsername.forgetExpired(now);
        byAddress.forgetExpired(now);
    }

    /**
     * Schlüssel, unter dem eine Adresse gezählt wird. IPv4-Adressen bleiben, wie sie sind. Eine IPv6-Adresse wird auf
     * ihr Netz gekürzt (die ersten 64 Bit, z. B. {@code 2001:db8:0:5::/64}); verschiedene Schreibweisen derselben
     * Adresse ergeben denselben Schlüssel. Was sich nicht als Adresse lesen lässt, zählt unverändert.
     */
    static String addressKey(String address) {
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

    /** Fehlversuche und Sperren für eine Art von Schlüssel (Benutzername oder Adresse) mit eigener Obergrenze. */
    private static final class Counter {
        private final int maxFailures;
        private final Map<String, Attempts> attemptsByKey = new HashMap<>();

        Counter(int maxFailures) {
            this.maxFailures = maxFailures;
        }

        OptionalLong secondsLocked(String key, Instant now) {
            Attempts attempts = attemptsByKey.get(key);
            if (attempts == null || attempts.lockedUntil == null || !attempts.lockedUntil.isAfter(now)) {
                return OptionalLong.empty();
            }
            long millis = Duration.between(now, attempts.lockedUntil).toMillis();
            return OptionalLong.of(Math.max(1, (millis + 999) / 1000));
        }

        void failed(String key, Instant now) {
            Attempts attempts = attemptsByKey.computeIfAbsent(key, k -> new Attempts());
            attempts.failures.addLast(now);
            if (attempts.failures.size() >= maxFailures) {
                attempts.lockedUntil = now.plus(WINDOW);
                attempts.failures.clear();
            }
        }

        void forget(String key) {
            attemptsByKey.remove(key);
        }

        void forgetExpired(Instant now) {
            Instant oldest = now.minus(WINDOW);
            attemptsByKey.values().removeIf(attempts -> {
                attempts.failures.removeIf(failure -> !failure.isAfter(oldest));
                if (attempts.lockedUntil != null && !attempts.lockedUntil.isAfter(now)) {
                    attempts.lockedUntil = null;
                }
                return attempts.failures.isEmpty() && attempts.lockedUntil == null;
            });
        }
    }

    /** Stand eines Schlüssels: Zeitpunkte der Fehlversuche und gegebenenfalls das Ende der Sperre. */
    private static final class Attempts {
        private final Deque<Instant> failures = new ArrayDeque<>();
        private Instant lockedUntil;
    }
}
