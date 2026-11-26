// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Grundlage der Tests für Teilen-Links (E10.1, E10.2, ENT-10, QZ-10) und das Löschen des Kontos: wie
 * {@link NotificationApiTestBase} (zwei Konten, Uhr, keine gespeicherten Meldungen), dazu Hilfen für
 * {@code POST /shares} und die öffentliche Ansicht {@code GET /public/shares/{token}}.
 *
 * <p>Die öffentliche Ansicht ruft jeder Test mit einem frischen {@link ApiClient} ohne Cookies auf (wie ein fremder
 * Browser). Jeder Client hat eine eigene Adresse; die Begrenzung der Abrufe je Adresse (60 je Minute) trifft deshalb
 * nur die Tests, die sie gezielt prüfen.
 */
public abstract class ShareApiTestBase extends NotificationApiTestBase {

    public static final String SHARES = ApiClient.API + "/shares";

    public static final String PUBLIC_SHARES = ApiClient.API + "/public/shares";

    /** Form von {@code Share.path}: Seiten-Route der SPA mit Token aus 22 Zeichen (Parameter {@code ShareToken}). */
    public static final String PATH_PATTERN = "/geteilt/[A-Za-z0-9_-]{22}";

    /** {@code POST /shares} mit diesen Personen in dieser Reihenfolge. */
    protected static ApiResponse createShare(ApiClient client, List<String> personIds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("personIds", personIds);
        return client.post(SHARES, body);
    }

    /** Legt einen Teilen-Link an (erwartet 201) und gibt das Token zurück. */
    protected static String share(ApiClient client, String... personIds) {
        ApiResponse response = createShare(client, List.of(personIds));
        assertThat(response.status()).as("Teilen-Link anlegen: %s", response).isEqualTo(201);
        return token(response.json());
    }

    /** Token aus {@code Share.path}; prüft dabei die Form des Pfads. */
    protected static String token(JsonNode share) {
        String path = share.path("path").asString();
        assertThat(path).as("path in %s", share).matches(PATH_PATTERN);
        return path.substring("/geteilt/".length());
    }

    /** {@code GET /public/shares/{token}} von einem frischen Browser ohne Anmeldung. */
    protected ApiResponse publicShare(String token) {
        return new ApiClient(port).get(PUBLIC_SHARES + "/" + token);
    }

    /** Öffentliche Ansicht; erwartet 200. */
    protected JsonNode publicShareOk(String token) {
        ApiResponse response = publicShare(token);
        assertThat(response.status()).as("öffentliche Ansicht: %s", response).isEqualTo(200);
        return response.json();
    }

    /** Labels der Personen in der öffentlichen Ansicht. */
    protected static List<String> labels(JsonNode publicShare) {
        List<String> labels = new ArrayList<>();
        publicShare.path("persons").forEach(p -> labels.add(p.path("label").asString()));
        return labels;
    }

    /** Titel je Person in der öffentlichen Ansicht, in der gelieferten Reihenfolge. */
    protected static List<List<String>> titlesPerPerson(JsonNode publicShare) {
        List<List<String>> result = new ArrayList<>();
        for (JsonNode person : publicShare.path("persons")) {
            List<String> titles = new ArrayList<>();
            person.path("items").forEach(i -> titles.add(i.path("title").asString()));
            result.add(titles);
        }
        return result;
    }

    /**
     * Vertrag getPublicShare: {@code Cache-Control: no-store}, {@code Referrer-Policy: no-referrer},
     * {@code X-Robots-Tag: noindex} – bei jeder Antwort unter {@code /public}, auch bei Fehlern.
     */
    protected static void assertPrivacyHeaders(ApiResponse response) {
        assertThat(response.header("Cache-Control").orElse(""))
                .as("Cache-Control in %s", response)
                .contains("no-store");
        assertThat(response.header("Referrer-Policy").orElse(""))
                .as("Referrer-Policy in %s", response)
                .isEqualTo("no-referrer");
        assertThat(response.header("X-Robots-Tag").orElse(""))
                .as("X-Robots-Tag in %s", response)
                .contains("noindex");
    }
}
