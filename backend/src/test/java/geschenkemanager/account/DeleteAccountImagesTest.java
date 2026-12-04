// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.ImageApiTestBase;
import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.TestAccounts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import tools.jackson.databind.JsonNode;

/**
 * Konto löschen mit Bildern (R.7, QZ-11; Regel Backend): Mit dem Konto verschwinden auch alle Bilddateien, die am
 * Eintrag und die Kopien in Teilen-Links. Wie {@code DeleteAccountTest} wird nur {@link TestAccounts#GRETA} gelöscht
 * und danach über den {@link AccountSeeder} wie bei einem Neustart wieder angelegt.
 */
@IntegrationTest
@DisplayName("Konto: löschen mit Bildern")
class DeleteAccountImagesTest extends ImageApiTestBase {

    @Autowired
    AccountSeeder seeder;

    ApiClient greta;

    @BeforeEach
    void loginGreta() {
        restartSeeder();
        greta = new ApiClient(port);
        assertThat(greta.login(TestAccounts.GRETA).status())
                .as("Anmeldung greta")
                .isEqualTo(200);
        deleteAllPersons(greta);
    }

    @AfterEach
    void restartSeeder() {
        seeder.run(new DefaultApplicationArguments());
    }

    @Test
    @DisplayName("QZ-11: Konto mit Bild am Eintrag und Kopie im Teilen-Link löschen → beide Dateien weg; das Bild von"
            + " anna bleibt")
    void deletesAllImageFiles() {
        assumeConversionAvailable();
        String max = personWithoutBirthday(greta, "Max");
        JsonNode gift = uploadJpeg(greta, id(createIdea(greta, max, "Buch")));
        String token = share(greta, max);
        JsonNode item =
                publicShareOk(token).path("persons").get(0).path("items").get(0);
        String copy = publicImageId(item, token);
        JsonNode annas = uploadJpeg(anna, id(createIdea(anna, personWithoutBirthday(anna, "Eva"), "Tee")));
        assertStored(imageId(gift));
        assertStored(copy);

        assertThat(greta.delete(ApiClient.API + "/account").status()).isEqualTo(204);

        assertNotStored(imageId(gift));
        assertNotStored(copy);
        assertStored(imageId(annas));
    }
}
