// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.suggestion;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.SuggestionApiTestBase;
import geschenkemanager.testsupport.TestAccounts;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Vorschläge gleichzeitig übernehmen (E12.9; Regel Backend: {@code accept} sperrt die Person, bevor die vorhandenen
 * Titel gelesen werden). Ein Doppelklick auf „übernehmen“ schickt dieselbe Anfrage zweimal fast gleichzeitig. Trotzdem
 * darf jede Idee nur einmal entstehen.
 *
 * <p>Der Test schickt dieselben Schlüssel aus mehreren Browsern (je eine eigene Sitzung von anna) im selben Moment und
 * wiederholt das mit mehreren Personen. Ohne die Sperre lesen die Anfragen die Titel, bevor eine von ihnen gespeichert
 * hat, und legen die Ideen mehrfach an.
 */
@IntegrationTest
@DisplayName("Vorschläge: gleichzeitig übernehmen")
class AcceptSuggestionsConcurrencyTest extends SuggestionApiTestBase {

    /** So viele Anfragen gehen je Runde gleichzeitig hinaus. */
    static final int PARALLEL = 4;

    /** So oft wird der Versuch mit einer neuen Person wiederholt. */
    static final int ROUNDS = 5;

    static final List<String> KEYS = List.of("kochen-kochkurs", "kochen-backbuch", "technik-powerbank");

    @Test
    @DisplayName("E12.9, Regel Backend: dieselben drei Schlüssel viermal gleichzeitig → jede Anfrage 200, jede Idee"
            + " genau einmal angelegt (zusammen drei), in jeder von fünf Runden")
    void sameKeysAtTheSameTime() throws Exception {
        List<ApiClient> browsers = new ArrayList<>();
        for (int i = 0; i < PARALLEL; i++) {
            ApiClient browser = new ApiClient(port);
            assertThat(browser.login(TestAccounts.ANNA).status())
                    .as("Anmeldung anna, Browser %d", i)
                    .isEqualTo(200);
            browsers.add(browser);
        }
        ExecutorService threads = Executors.newFixedThreadPool(PARALLEL);
        try {
            for (int round = 0; round < ROUNDS; round++) {
                String person = personWithoutBirthday(anna, "Person " + round);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<ApiResponse>> answers = new ArrayList<>();
                for (ApiClient browser : browsers) {
                    answers.add(threads.submit(() -> {
                        start.await();
                        return accept(browser, person, KEYS);
                    }));
                }
                start.countDown();

                int created = 0;
                for (Future<ApiResponse> answer : answers) {
                    ApiResponse response = answer.get(60, TimeUnit.SECONDS);
                    assertThat(response.status())
                            .as("Runde %d: %s", round, response)
                            .isEqualTo(200);
                    created += response.json().path("items").size();
                }
                assertThat(created)
                        .as("Runde %d: neu angelegte Ideen in allen Antworten zusammen", round)
                        .isEqualTo(3);
                assertThat(titles(listGifts(anna, person)))
                        .as("Runde %d: Einträge der Person", round)
                        .containsExactlyInAnyOrder("Kochkurs", "Backbuch", "Powerbank");
            }
        } finally {
            threads.shutdownNow();
        }
    }
}
