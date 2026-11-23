// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import geschenkemanager.occasion.OccasionRepository;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Überträgt beim Start die Konten aus den Einstellungen ({@link AccountProperties}) in die Datenbank.
 *
 * <p>Fehlende Konten werden angelegt, jedes mit seinen festen Anlässen Geburtstag und Weihnachten (E3.1); bei
 * vorhandenen werden Passwort, Anzeigename und das Kennzeichen „Testkonto“ übernommen. Konten, die nicht mehr in den
 * Einstellungen stehen, bleiben mit ihren Daten erhalten, können sich aber nicht mehr anmelden. Sind die
 * Einstellungen fehlerhaft, startet die Anwendung nicht: So fällt ein Fehler am Server sofort auf und nicht erst beim
 * ersten Anmeldeversuch.
 */
@Component
public class AccountSeeder implements ApplicationRunner {

    /** Mindestlänge der Passwörter (QZ-09, ENT-08). */
    static final int MIN_PASSWORD_LENGTH = 15;

    private static final Logger LOG = LoggerFactory.getLogger(AccountSeeder.class);

    private final AccountProperties properties;
    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final OccasionRepository occasions;

    AccountSeeder(
            AccountProperties properties,
            AccountRepository accounts,
            PasswordEncoder passwordEncoder,
            OccasionRepository occasions) {
        this.properties = properties;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.occasions = occasions;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        check();
        accounts.deactivateAll();
        for (AccountProperties.Entry entry : properties.accounts()) {
            Optional<Account> existing = accounts.findAnyByUsername(entry.username());
            UUID id = existing.map(Account::id).orElseGet(UUID::randomUUID);
            if (existing.isEmpty()) {
                accounts.insert(new Account(
                        id,
                        entry.username(),
                        passwordEncoder.encode(entry.password()),
                        entry.displayName(),
                        entry.testAccount()));
            } else {
                Account account = existing.get();
                // Der Hash wird nur neu gerechnet, wenn das Passwort in den Einstellungen geändert wurde.
                String hash = passwordEncoder.matches(entry.password(), account.passwordHash())
                        ? account.passwordHash()
                        : passwordEncoder.encode(entry.password());
                accounts.update(
                        new Account(account.id(), account.username(), hash, entry.displayName(), entry.testAccount()));
            }
            occasions.createFixedOccasions(id);
        }
        if (properties.accounts().isEmpty()) {
            LOG.warn("Keine Konten in den Einstellungen (geschenke.accounts); niemand kann sich anmelden.");
        }
    }

    /** Prüft die Einstellungen; die Meldung nennt die Stelle, aber nie ein Passwort. */
    private void check() {
        Set<String> usernames = new HashSet<>();
        for (int i = 0; i < properties.accounts().size(); i++) {
            AccountProperties.Entry entry = properties.accounts().get(i);
            String where = "geschenke.accounts[" + i + "]";
            if (entry.username() == null || entry.username().isBlank()) {
                throw new IllegalStateException(where + ".username fehlt");
            }
            if (!entry.username().equals(entry.username().strip())
                    || entry.username().length() > 64) {
                throw new IllegalStateException(where + ".username: höchstens 64 Zeichen, ohne Leerzeichen am Rand");
            }
            if (!usernames.add(entry.username())) {
                throw new IllegalStateException(where + ".username kommt doppelt vor");
            }
            if (entry.password() == null || entry.password().length() < MIN_PASSWORD_LENGTH) {
                throw new IllegalStateException(where + ".password: mindestens " + MIN_PASSWORD_LENGTH + " Zeichen");
            }
            if (entry.password().length() > 128) {
                throw new IllegalStateException(where + ".password: höchstens 128 Zeichen");
            }
            if (entry.displayName() == null || entry.displayName().isBlank()) {
                throw new IllegalStateException(where + ".display-name fehlt");
            }
        }
    }
}
