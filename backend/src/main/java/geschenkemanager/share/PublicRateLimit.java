// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.share;

import geschenkemanager.common.ClientAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import org.springframework.stereotype.Component;

/**
 * Begrenzt die Abrufe unter {@code /public} je Adresse des Clients: höchstens 60 in einer Minute. Das bremst jemanden,
 * der Tokens durchprobiert. Auch Abrufe mit falschem Token (404) zählen deshalb mit.
 *
 * <p>Gleitendes Fenster: Je Adresse merkt sich die Klasse die Zeitpunkte der gezählten Abrufe. Ein Abruf verfällt
 * genau 60 Sekunden nach seinem Zeitpunkt. Sind 60 unverfallene Abrufe gemerkt, wird der nächste abgewiesen. Ein
 * abgewiesener Abruf wird nicht gezählt, sonst würde jeder weitere Versuch die Wartezeit verlängern.
 *
 * <p>IPv6-Adressen zählen je Netz (siehe {@link ClientAddress}). Die Zähler liegen im Arbeitsspeicher wie bei den
 * Anmeldeversuchen: Nach einem Neustart beginnen sie von vorn.
 */
@Component
public class PublicRateLimit {

    static final int MAX_REQUESTS = 60;
    static final Duration WINDOW = Duration.ofMinutes(1);

    private final Clock clock;

    /** Je Adresse die Zeitpunkte der gezählten Abrufe, der älteste vorn. */
    private final Map<String, Deque<Instant>> requestsByAddress = new HashMap<>();

    PublicRateLimit(Clock clock) {
        this.clock = clock;
    }

    /**
     * Zählt einen Abruf von dieser Adresse, wenn er erlaubt ist.
     *
     * @return leer, wenn der Abruf erlaubt ist und gezählt wurde. Sonst die Sekunden, bis der älteste gezählte Abruf
     *     verfällt und wieder ein Abruf möglich ist (aufgerundet, mindestens 1), für den Header {@code Retry-After}
     */
    public synchronized OptionalLong secondsToWait(String address) {
        Instant now = clock.instant();
        forgetExpired(now);
        Deque<Instant> requests =
                requestsByAddress.computeIfAbsent(ClientAddress.key(address), k -> new ArrayDeque<>());
        if (requests.size() < MAX_REQUESTS) {
            requests.addLast(now);
            return OptionalLong.empty();
        }
        long millis = Duration.between(now, requests.peekFirst().plus(WINDOW)).toMillis();
        return OptionalLong.of(Math.max(1, (millis + 999) / 1000));
    }

    /**
     * Vergisst verfallene Abrufe aller Adressen und Adressen ohne Abrufe. Das geschieht bei jedem Abruf, damit die
     * Liste nicht mit beliebig vielen Adressen wächst.
     */
    private void forgetExpired(Instant now) {
        requestsByAddress.values().removeIf(requests -> {
            while (!requests.isEmpty() && !requests.peekFirst().plus(WINDOW).isAfter(now)) {
                requests.removeFirst();
            }
            return requests.isEmpty();
        });
    }
}
