// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import geschenkemanager.account.AccountRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Erzeugungslauf für Benachrichtigungen (ENT-04, E6.2 „automatisch (täglich)“): gleicht für jedes Konto die
 * gespeicherten Meldungen mit den fälligen ab ({@link NotificationService#generate}).
 *
 * <p>Er läuft täglich um 00:05 Uhr Wiener Zeit und einmal beim Start der Anwendung, falls sie um 00:05 Uhr nicht lief.
 * Zusätzlich gleicht jeder Abruf der Benachrichtigungen das eigene Konto ab. Der Lauf ist deshalb keine Voraussetzung
 * dafür, dass Meldungen stimmen. Er sorgt nur dafür, dass sie schon gespeichert sind, bevor jemand nachsieht.
 *
 * <p>Jedes Konto wird in einer eigenen Transaktion abgeglichen. Ein Fehler bei einem Konto wird protokolliert und
 * hält weder die anderen Konten noch den Start der Anwendung auf.
 */
@Component
public class NotificationScheduler implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationScheduler.class);

    private final AccountRepository accounts;
    private final NotificationService notifications;

    NotificationScheduler(AccountRepository accounts, NotificationService notifications) {
        this.accounts = accounts;
        this.notifications = notifications;
    }

    /**
     * Der tägliche Lauf. Die Zeitangabe liest sich Sekunde, Minute, Stunde, Tag, Monat, Wochentag. Die Zone steht
     * dabei, weil der Server in UTC läuft: 00:05 Uhr in Wien ist im Winter 23:05 UTC, im Sommer 22:05 UTC.
     */
    @Scheduled(cron = "0 5 0 * * *", zone = "Europe/Vienna")
    public void daily() {
        generateForAllAccounts();
    }

    /** Einmal beim Start, nachdem die Anwendung fertig aufgebaut ist. */
    @Override
    public void run(ApplicationArguments args) {
        generateForAllAccounts();
    }

    private void generateForAllAccounts() {
        int failed = 0;
        for (UUID accountId : accounts.findAllIds()) {
            try {
                notifications.generate(accountId);
            } catch (RuntimeException e) {
                failed++;
                LOG.error("Benachrichtigungen für Konto {} nicht erzeugt", accountId, e);
            }
        }
        LOG.info("Erzeugungslauf Benachrichtigungen beendet, Konten mit Fehler: {}", failed);
    }
}
