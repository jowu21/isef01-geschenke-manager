// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.NotificationApiTestBase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.support.SimpleTriggerContext;
import tools.jackson.databind.JsonNode;

/**
 * Erzeugungslauf (ENT-04, E6.2 „automatisch (täglich)“, QZ-17 „Tests für … Scheduler“): täglich um 00:05 Uhr
 * Europe/Vienna, zusätzlich bei jedem Abruf (Regel Backend). Geprüft wird über den bei Spring angemeldeten Zeitplan
 * und einen direkten Aufruf genau dieses Laufs mit der {@code TestClock}, nicht über echte Zeit.
 *
 * <p>Gesucht wird der einzige Cron-Lauf der Anwendung: Spring verpackt jeden Lauf in eine eigene Hülle, deren
 * {@code toString()} „Klasse.Methode“ des Laufs nennt; Läufe der Anwendung beginnen mit {@code geschenkemanager.}. Ob
 * er per Annotation, mit Platzhalter oder programmatisch angemeldet ist, bleibt frei; geprüft wird sein Verhalten.
 */
@IntegrationTest
@DisplayName("Benachrichtigungen: täglicher Lauf")
class NotificationSchedulerTest extends NotificationApiTestBase {

    @Autowired
    ApplicationContext context;

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "Winterzeit (UTC+1), 2026-11-21T12:00:00Z, 2026-11-21T23:05:00Z",
        "Sommerzeit (UTC+2), 2027-06-30T12:00:00Z, 2027-06-30T22:05:00Z"
    })
    @DisplayName("ENT-04, QZ-17: genau ein Cron-Lauf der Anwendung; nächste Ausführung um 00:05 Wiener Zeit")
    void scheduledDailyAtFiveAfterMidnightVienna(String label, String now, String expected) {
        CronTask run = dailyRun();

        Instant next = run.getTrigger()
                .nextExecution(new SimpleTriggerContext(Clock.fixed(Instant.parse(now), ZoneOffset.UTC)));

        assertThat(next).isEqualTo(Instant.parse(expected));
    }

    @Test
    @DisplayName("E6.2, E7.1: der Lauf erzeugt ohne Abruf die fälligen Meldungen aller Konten; zweiter Lauf und Abruf"
            + " danach erzeugen nichts doppelt, issuedOn ist der Lauftag")
    void runCreatesForAllAccountsWithoutRequest() {
        String max = birthdayPerson(anna, "Max", 10, 12, 1990);
        String bob = birthdayPerson(bert, "Bob", 12, 12, 1990);

        dailyRun().getRunnable().run();

        assertThat(rowsMentioning("notification", max)).as("Meldung von anna").isEqualTo(1);
        assertThat(rowsMentioning("notification", bob)).as("Meldung von bert").isEqualTo(1);

        clock.setToday(LocalDate.of(2026, 11, 22));
        dailyRun().getRunnable().run();
        JsonNode notification = onlyNotification(anna);

        assertThat(rowsMentioning("notification", max))
                .as("nach zweitem Lauf und Abruf")
                .isEqualTo(1);
        assertThat(notification.path("issuedOn").asString()).isEqualTo("2026-11-21");
    }

    @Test
    @DisplayName("E7.1, Nachholregel: Lauf am 15.12. ohne vorherigen Lauf erzeugt nur die Weihnachtsmeldung vom 15.12.")
    void runCreatesChristmasNotification() {
        christmasPerson(anna, "Paula");
        clock.setToday(LocalDate.of(2026, 12, 15));

        dailyRun().getRunnable().run();

        assertThat(storedNotifications()).as("gespeichert nach dem Lauf").isEqualTo(1);
        assertThat(onlyNotification(anna).path("issuedOn").asString()).isEqualTo("2026-12-15");
        assertThat(storedNotifications()).as("gespeichert nach dem Abruf").isEqualTo(1);
    }

    /** Der Cron-Lauf der Anwendung (ohne Läufe von Spring); schlägt fehl, wenn es nicht genau einer ist. */
    private CronTask dailyRun() {
        List<CronTask> runs = new ArrayList<>();
        for (ScheduledTaskHolder holder :
                context.getBeansOfType(ScheduledTaskHolder.class).values()) {
            for (ScheduledTask task : holder.getScheduledTasks()) {
                if (task.getTask() instanceof CronTask cron
                        && cron.getRunnable().toString().startsWith("geschenkemanager.")) {
                    runs.add(cron);
                }
            }
        }
        assertThat(runs).as("Cron-Läufe der Anwendung").hasSize(1);
        return runs.getFirst();
    }
}
