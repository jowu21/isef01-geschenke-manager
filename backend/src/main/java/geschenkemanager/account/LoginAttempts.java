// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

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
 * Begrenzt die Anmeldeversuche je Benutzername (QZ-09).
 *
 * <p>Gezählt werden die Fehlversuche der letzten 15 Minuten. Mit dem fünften ist der Benutzername gesperrt, bis 15
 * Minuten nach diesem fünften Fehlversuch vergangen sind; so lange wird auch das richtige Passwort abgewiesen. Das gilt
 * ebenso für Namen, die es nicht gibt, sonst würde die Sperre verraten, welche Konten existieren.
 *
 * <p>Die Zähler liegen im Arbeitsspeicher: Nach einem Neustart der Anwendung beginnen sie von vorn.
 */
@Component
public class LoginAttempts {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    /**
     * So viele Anmeldungen werden höchstens gleichzeitig geprüft. Jede Prüfung rechnet einen Argon2id-Hash und braucht
     * dafür viel Speicher; die Obergrenze schützt den Server vor einer Flut von Anmeldeversuchen.
     */
    private static final int PARALLEL_CHECKS = 16;

    private final Clock clock;
    private final Map<String, Attempts> byUsername = new HashMap<>();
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
     * derselben Reihe steht, wartet aufeinander.
     */
    public <T> T oneAtATime(String username, Supplier<T> attempt) {
        synchronized (turns[Math.floorMod(username.hashCode(), turns.length)]) {
            return attempt.get();
        }
    }

    /** Restliche Sekunden der Sperre für diesen Benutzernamen (mindestens 1); leer, wenn er nicht gesperrt ist. */
    public synchronized OptionalLong secondsLocked(String username) {
        Instant now = clock.instant();
        forgetExpired(now);
        Attempts attempts = byUsername.get(username);
        if (attempts == null || attempts.lockedUntil == null || !attempts.lockedUntil.isAfter(now)) {
            return OptionalLong.empty();
        }
        long millis = Duration.between(now, attempts.lockedUntil).toMillis();
        return OptionalLong.of(Math.max(1, (millis + 999) / 1000));
    }

    /** Merkt einen Fehlversuch; der fünfte innerhalb von 15 Minuten sperrt den Benutzernamen. */
    public synchronized void failed(String username) {
        Instant now = clock.instant();
        forgetExpired(now);
        Attempts attempts = byUsername.computeIfAbsent(username, name -> new Attempts());
        attempts.failures.addLast(now);
        if (attempts.failures.size() >= MAX_FAILURES) {
            attempts.lockedUntil = now.plus(WINDOW);
            attempts.failures.clear();
        }
    }

    /** Eine erfolgreiche Anmeldung setzt den Zähler zurück. */
    public synchronized void succeeded(String username) {
        byUsername.remove(username);
        forgetExpired(clock.instant());
    }

    /**
     * Vergisst Fehlversuche, die älter als 15 Minuten sind, und abgelaufene Sperren. Das geschieht bei jedem
     * Anmeldeversuch, damit die Liste nicht mit beliebig vielen erfundenen Benutzernamen wächst.
     */
    private void forgetExpired(Instant now) {
        Instant oldest = now.minus(WINDOW);
        byUsername.values().removeIf(attempts -> {
            attempts.failures.removeIf(failure -> !failure.isAfter(oldest));
            if (attempts.lockedUntil != null && !attempts.lockedUntil.isAfter(now)) {
                attempts.lockedUntil = null;
            }
            return attempts.failures.isEmpty() && attempts.lockedUntil == null;
        });
    }

    /** Stand eines Benutzernamens: Zeitpunkte der Fehlversuche und gegebenenfalls das Ende der Sperre. */
    private static final class Attempts {
        private final Deque<Instant> failures = new ArrayDeque<>();
        private Instant lockedUntil;
    }
}
