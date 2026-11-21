// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.IntegrationTest;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;
import org.yaml.snakeyaml.Yaml;

/**
 * Vertragstest: Die Endpunkte der Anwendung stimmen mit {@code docs/api/openapi.yaml} überein. Der Vertrag zwischen
 * Frontend und Backend darf nur per Pull Request geändert werden ({@code docs/api/README.md}); dieser Test erkennt in
 * der CI, wenn die Umsetzung davon abweicht.
 *
 * <p>Verglichen werden Methode und Pfad. Endpunkte, die noch nicht umgesetzt sind, stehen in {@link #NOT_YET_IMPLEMENTED};
 * jeder PR streicht dort, was er umsetzt. Außerhalb des Vertrags erlaubt sind nur {@link #ALLOWED_OUTSIDE_CONTRACT}
 * und die Test-Endpunkte unter {@code /api/v1/_test/}.
 */
@IntegrationTest
@DisplayName("Vertrag OpenAPI: openapi.yaml ↔ Endpunkte der Anwendung")
class OpenApiContractTest {

    /** Lage des Vertrags im Repository. */
    static final Path OPENAPI = Path.of("docs", "api", "openapi.yaml");

    /** Nur für Tests, nicht Teil des Vertrags. */
    static final String TEST_ONLY_PREFIX = ApiClient.API + "/_test/";

    /** Pfade, die Spring selbst anlegt und die nicht im Vertrag stehen (Fehlerseite von Spring Boot). */
    static final Set<String> ALLOWED_OUTSIDE_CONTRACT = Set.of("/error");

    /** Noch nicht umgesetzt ({@code operationId}); schrumpft mit jedem PR. */
    static final Set<String> NOT_YET_IMPLEMENTED = Set.of(
            // Anmeldung, Konto
            "getCsrf",
            "login",
            "logout",
            "getAccount",
            "deleteAccount",
            "resetTestData",
            // Personen
            "listPersons",
            "createPerson",
            "getPerson",
            "updatePerson",
            "deletePerson",
            // Anlässe
            "listOccasions",
            "createOccasion",
            "getOccasion",
            "updateOccasion",
            "deleteOccasion",
            "setOccasionPersons",
            // Geschenke, Aufgaben, Gesamtliste
            "listGifts",
            "createGift",
            "getGift",
            "updateGift",
            "deleteGift",
            "convertGift",
            "giveGift",
            "revertGift",
            "createTask",
            "updateTask",
            "deleteTask",
            "getGiftList",
            // Bilder
            "putGiftImage",
            "getGiftImage",
            "deleteGiftImage",
            // Vorschläge
            "listSuggestions",
            "acceptSuggestions",
            // Tags
            "listTags",
            // Benachrichtigungen
            "listNotifications",
            "getUnreadCount",
            "markNotificationRead",
            // Teilen
            "createShare",
            "getPublicShare",
            "getPublicShareImage");

    @Autowired
    ApplicationContext context;

    /** Vertrag: „METHODE /api/v1/pfad“ (Pfadvariablen als {}) → operationId. */
    Map<String, String> contract;

    /** Alle Endpunkte der Anwendung: „METHODE /pfad“ (Pfadvariablen als {}), ungefiltert. */
    Set<String> allMappings;

    /** Endpunkte der Anwendung, die im Vertrag stehen müssen (ohne Test-Endpunkte und erlaubte Ausnahmen). */
    Set<String> implemented;

    @BeforeEach
    void load() throws IOException {
        contract = readContract();
        allMappings = readAllMappings();
        implemented = new TreeSet<>();
        for (String endpoint : allMappings) {
            String path = endpoint.substring(endpoint.indexOf(' ') + 1);
            if (!path.startsWith(TEST_ONLY_PREFIX) && !ALLOWED_OUTSIDE_CONTRACT.contains(path)) {
                implemented.add(endpoint);
            }
        }
    }

    @Test
    @DisplayName("Vertrag OpenAPI: Jeder Endpunkt der Anwendung steht im Vertrag (außer /error und Test-Endpunkten)")
    void everyImplementedEndpointIsInContract() {
        assertThat(contract.keySet())
                .as("Endpunkte der Anwendung, die nicht in openapi.yaml stehen")
                .containsAll(implemented);
    }

    @Test
    @DisplayName(
            "Vertrag OpenAPI: Jeder Vertragsendpunkt ist umgesetzt oder steht auf der Liste „noch nicht umgesetzt“")
    void everyContractEndpointIsImplementedOrListed() {
        Set<String> missing = new TreeSet<>();
        contract.forEach((endpoint, operationId) -> {
            if (!implemented.contains(endpoint) && !NOT_YET_IMPLEMENTED.contains(operationId)) {
                missing.add(operationId + " (" + endpoint + ")");
            }
        });
        assertThat(missing).as("weder umgesetzt noch als fehlend gelistet").isEmpty();
    }

    @Test
    @DisplayName("Vertrag OpenAPI: Umgesetzte Endpunkte stehen nicht mehr auf der Liste „noch nicht umgesetzt“")
    void implementedEndpointsAreRemovedFromList() {
        Set<String> stillListed = new TreeSet<>();
        contract.forEach((endpoint, operationId) -> {
            if (implemented.contains(endpoint) && NOT_YET_IMPLEMENTED.contains(operationId)) {
                stillListed.add(operationId);
            }
        });
        assertThat(stillListed)
                .as("umgesetzt, aber noch in NOT_YET_IMPLEMENTED")
                .isEmpty();
    }

    @Test
    @DisplayName("Vertrag OpenAPI: Die Liste „noch nicht umgesetzt“ enthält nur operationIds aus dem Vertrag")
    void listContainsOnlyKnownOperationIds() {
        assertThat(contract.values()).containsAll(NOT_YET_IMPLEMENTED);
    }

    @Test
    @DisplayName("Vertrag OpenAPI, Gegenprobe: Der Vertrag wurde gelesen (41 Operationen in Fassung 1.0.0)")
    void contractWasRead() {
        assertThat(contract).hasSize(41);
    }

    @Test
    @DisplayName("Vertrag OpenAPI, Gegenprobe: Endpunkte werden ausgelesen, mit Präfix /api/v1 aus Spring MVC")
    void mappingsAreReadWithPrefix() {
        assertThat(allMappings).contains("POST " + TEST_ONLY_PREFIX + "echo");
    }

    // ---------------------------------------------------------------- Vertrag lesen

    @SuppressWarnings("unchecked")
    static Map<String, String> readContract() throws IOException {
        Map<String, Object> root;
        try (Reader reader = Files.newBufferedReader(findOpenApi())) {
            root = new Yaml().load(reader);
        }
        Map<String, String> result = new TreeMap<>();
        Map<String, Object> paths = (Map<String, Object>) root.get("paths");
        paths.forEach((path, item) -> ((Map<String, Object>) item).forEach((key, operation) -> {
            if (isHttpMethod(key)) {
                Object operationId = ((Map<String, Object>) operation).get("operationId");
                if (!(operationId instanceof String id) || id.isBlank()) {
                    fail("openapi.yaml: %s %s hat keine operationId", key.toUpperCase(), path);
                    return;
                }
                result.put(key.toUpperCase() + " " + normalize(ApiClient.API + path), id);
            }
        }));
        return result;
    }

    /**
     * Sucht {@code docs/api/openapi.yaml} vom Arbeitsverzeichnis aufwärts; so läuft der Test aus {@code backend/}
     * (Maven) ebenso wie aus dem Wurzelordner (IDE).
     */
    static Path findOpenApi() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(OPENAPI);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return fail(
                "docs/api/openapi.yaml nicht gefunden (gesucht ab %s aufwärts)",
                Path.of("").toAbsolutePath());
    }

    static boolean isHttpMethod(String key) {
        return Set.of("get", "put", "post", "delete", "patch", "head", "options")
                .contains(key);
    }

    /**
     * Ersetzt jede Pfadvariable durch {}, damit {@code {personId}} und {@code {id}} gleich zählen. Zählt die Klammern
     * mit, damit auch Muster wie {@code {token:[A-Za-z0-9_-]{22}}} als eine Variable gelten.
     */
    static String normalize(String path) {
        StringBuilder result = new StringBuilder();
        int depth = 0;
        for (char c : path.toCharArray()) {
            if (c == '{') {
                if (depth == 0) {
                    result.append("{}");
                }
                depth++;
            } else if (c == '}') {
                depth--;
            } else if (depth == 0) {
                result.append(c);
            }
        }
        return result.toString();
    }

    // ---------------------------------------------------------------- Anwendung lesen

    Set<String> readAllMappings() {
        Set<String> result = new TreeSet<>();
        for (RequestMappingHandlerMapping mapping :
                context.getBeansOfType(RequestMappingHandlerMapping.class).values()) {
            for (RequestMappingInfo info : mapping.getHandlerMethods().keySet()) {
                assertThat(info.getPathPatternsCondition())
                        .as("Endpunkt %s ohne PathPattern (anderer Pfadvergleich eingestellt?)", info)
                        .isNotNull();
                for (PathPattern pattern : info.getPathPatternsCondition().getPatterns()) {
                    String path = pattern.getPatternString();
                    Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
                    if (methods.isEmpty()) {
                        assertThat(ALLOWED_OUTSIDE_CONTRACT)
                                .as("Endpunkt %s ohne festgelegte HTTP-Methode", path)
                                .contains(path);
                        result.add("ANY " + normalize(path));
                    }
                    for (RequestMethod method : methods) {
                        result.add(method.name() + " " + normalize(path));
                    }
                }
            }
        }
        return result;
    }
}
