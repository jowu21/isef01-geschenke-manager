// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ApiResponse;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.PersonBody;
import geschenkemanager.testsupport.ShareApiTestBase;
import geschenkemanager.testsupport.TestAccounts;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import tools.jackson.databind.JsonNode;

/**
 * Konto löschen (R.7, QZ-11; Vertrag deleteAccount): löscht alle Daten einschließlich Teilen-Links und beendet alle
 * Sitzungen des Kontos; jede Anfrage prüft, ob das Konto noch existiert (Regel Backend). Danach 0 Datensätze und 0
 * Links des Kontos (QZ-11).
 *
 * <p>Gelöscht wird nur {@link TestAccounts#GRETA}. Nach jedem Test legt der {@link AccountSeeder} das Konto wie bei
 * einem Neustart wieder an (Regel Backend: ein gelöschtes Testkonto entsteht beim nächsten Start leer neu), damit kein
 * anderer Test ein fehlendes Konto trifft.
 */
@IntegrationTest
@DisplayName("Konto: löschen")
class DeleteAccountTest extends ShareApiTestBase {

    static final String ACCOUNT = ApiClient.API + "/account";

    @Autowired
    AccountSeeder seeder;

    /** Angemeldet als greta (erste Sitzung). */
    ApiClient greta;

    @BeforeEach
    void loginGreta() {
        restartSeeder();
        greta = new ApiClient(port);
        assertThat(greta.login(TestAccounts.GRETA).status())
                .as("Anmeldung greta")
                .isEqualTo(200);
        deleteAllPersons(greta);
        deleteCustomOccasions(greta);
    }

    @AfterEach
    void restartSeeder() {
        seeder.run(new DefaultApplicationArguments());
    }

    @Test
    @DisplayName("R.7, QZ-11: 204 ohne Body; danach keine Zeile mehr mit einer Kennung des Kontos (Konto, Personen,"
            + " Zuweisungen, Anlässe, Einträge, Aufgaben, Meldungen, Teilen-Links), Link → 404, Anmeldung → 401")
    void deletesEverything() {
        List<String> ids = new ArrayList<>();
        String accountId = accountId("greta");
        ids.add(accountId);
        String wedding = createOccasion(greta, "Hochzeit", "2027-05-01", "ONCE");
        ids.add(wedding);
        ids.add(birthdayId(greta));
        ids.add(christmasId(greta));
        JsonNode max = createPerson(
                greta,
                PersonBody.create("Max", "Freund")
                        .birthday(10, 12, 1990)
                        .note("Notiz")
                        .occasionIds(List.of(birthdayId(greta), christmasId(greta), wedding)));
        ids.add(id(max));
        JsonNode idea = createIdea(greta, id(max), "Buch", wedding);
        JsonNode gift = inProgressGift(greta, id(max), "Rad", christmasId(greta));
        JsonNode given = givenGift(greta, id(max), "Altes", "2026-11-01");
        for (JsonNode entry : List.of(idea, gift, given)) {
            ids.add(id(entry));
            entry.path("tasks").forEach(t -> ids.add(id(t)));
        }
        ids.add(id(onlyNotification(greta)));
        String token = share(greta, id(max));
        assertThat(publicShareOk(token).path("persons")).hasSize(1);

        ApiResponse response = greta.delete(ACCOUNT);

        assertThat(response.status()).as("%s", response).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        assertThat(tablesMentioning(ids)).as("Zeilen mit Kennungen des Kontos").isEmpty();
        assertProblem(publicShare(token), 404, "NOT_FOUND");
        assertProblem(new ApiClient(port).login(TestAccounts.GRETA), 401, "BAD_CREDENTIALS");
    }

    @Test
    @DisplayName("R.7, Vertrag deleteAccount: beendet alle Sitzungen – die löschende und eine zweite Sitzung (anderer"
            + " Browser) → 401 NOT_AUTHENTICATED")
    void endsAllSessions() {
        ApiClient phone = new ApiClient(port);
        assertThat(phone.login(TestAccounts.GRETA).status()).isEqualTo(200);
        assertThat(phone.get(ACCOUNT).status()).isEqualTo(200);

        assertThat(greta.delete(ACCOUNT).status()).isEqualTo(204);

        assertProblem(greta.get(ACCOUNT), 401, "NOT_AUTHENTICATED");
        assertProblem(phone.get(ACCOUNT), 401, "NOT_AUTHENTICATED");
        assertProblem(phone.get(PERSONS), 401, "NOT_AUTHENTICATED");
    }

    @Test
    @DisplayName(
            "QZ-08, QZ-11: andere Konten bleiben unberührt (Personen, Einträge, Meldungen, Teilen-Link," + " Sitzung)")
    void otherAccountsUntouched() {
        String annasMax = birthdayPerson(anna, "Max", 10, 12, 1990);
        createIdea(anna, annasMax, "Buch");
        String annasToken = share(anna, annasMax);
        JsonNode annasNotification = onlyNotification(anna);
        String gretasMax = birthdayPerson(greta, "Max", 10, 12, 1990);
        createIdea(greta, gretasMax, "Buch");
        share(greta, gretasMax);
        onlyNotification(greta);
        List<JsonNode> annasGifts = listGifts(anna);

        assertThat(greta.delete(ACCOUNT).status()).isEqualTo(204);

        assertThat(listPersons(anna)).extracting(p -> id(p)).containsExactly(annasMax);
        assertThat(listGifts(anna)).isEqualTo(annasGifts);
        assertThat(onlyNotification(anna)).isEqualTo(annasNotification);
        assertThat(publicShareOk(annasToken).path("persons")).hasSize(1);
    }

    @Test
    @DisplayName("Regel Backend: nach einem Neustart legt der Kontenabgleich das gelöschte Testkonto leer wieder an"
            + " (nur Geburtstag und Weihnachten, keine Personen, keine Meldungen)")
    void seederRecreatesEmptyAccount() {
        birthdayPerson(greta, "Max", 10, 12, 1990);
        String oldId = accountId("greta");
        assertThat(greta.delete(ACCOUNT).status()).isEqualTo(204);

        restartSeeder();

        ApiClient again = new ApiClient(port);
        assertThat(again.login(TestAccounts.GRETA).status()).isEqualTo(200);
        assertThat(accountId("greta")).isNotEqualTo(oldId);
        assertThat(listPersons(again)).isEmpty();
        assertThat(listOccasions(again))
                .extracting(o -> o.path("kind").asString())
                .containsExactlyInAnyOrder("BIRTHDAY", "CHRISTMAS");
        assertThat(notifications(again)).isEmpty();
    }
}
