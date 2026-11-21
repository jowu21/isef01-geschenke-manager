// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/**
 * Prüfungen für Fehlerantworten nach RFC 9457 (Schema {@code Problem} in {@code openapi.yaml}).
 *
 * <p>Geprüft werden Status, Content-Type, {@code code}, {@code status} im Body und das Vorhandensein von
 * {@code type} und {@code title}; die Texte selbst nicht, damit Formulierungen änderbar bleiben. Der Vertrag verlangt
 * neutrale Texte ohne interne Klassennamen; deshalb darf der Body keine technischen Einzelheiten enthalten.
 */
public final class ProblemAssertions {

    private ProblemAssertions() {}

    /** Prüft eine Fehlerantwort und gibt den Body zurück. */
    public static JsonNode assertProblem(ApiResponse response, int status, String code) {
        assertThat(response.status()).as("HTTP-Status von %s", response).isEqualTo(status);

        String contentType = response.header("Content-Type").orElse("");
        assertThat(contentType).as("Content-Type von %s", response).isNotBlank();
        MediaType mediaType = MediaType.parseMediaType(contentType);
        assertThat(mediaType.getType() + "/" + mediaType.getSubtype())
                .as("Content-Type von %s", response)
                .isEqualTo("application/problem+json");

        JsonNode problem = response.json();
        assertThat(problem.path("code").asString()).as("code in %s", response).isEqualTo(code);
        assertThat(problem.path("status").isIntegralNumber())
                .as("status ist eine Ganzzahl in %s", response)
                .isTrue();
        assertThat(problem.path("status").asInt())
                .as("status im Body von %s", response)
                .isEqualTo(status);
        assertThat(problem.path("type").asString()).as("type in %s", response).isNotBlank();
        assertThat(problem.path("title").asString()).as("title in %s", response).isNotBlank();

        assertThat(problem.has("trace")).as("kein trace in %s", response).isFalse();
        assertThat(problem.has("exception"))
                .as("kein exception in %s", response)
                .isFalse();
        // Gilt für den ganzen Body, also auch für type: Eine Adresse wie "/api/problems/validation" ist richtig,
        // ein Paket- oder Klassenname (z. B. "geschenkemanager.common...") nicht.
        assertThat(response.body())
                .as("keine Klassennamen in %s", response)
                .doesNotContain(
                        "java.", "jakarta.", "tools.jackson", "org.springframework", "geschenkemanager.", "Exception");
        return problem;
    }

    /**
     * Prüft einen Eingabefehler (400 {@code VALIDATION_FAILED}) mit <b>genau einem</b> Feldfehler unter
     * {@code errors[]}.
     */
    public static JsonNode assertFieldError(ApiResponse response, String field, String fieldCode) {
        return assertFieldErrors(response, field + ":" + fieldCode);
    }

    /**
     * Prüft einen Eingabefehler (400 {@code VALIDATION_FAILED}) mit genau diesen Feldfehlern, Reihenfolge beliebig;
     * je Eintrag {@code "feld:code"}, z. B. {@code "name:REQUIRED"}.
     */
    public static JsonNode assertFieldErrors(ApiResponse response, String... expected) {
        JsonNode problem = assertProblem(response, 400, "VALIDATION_FAILED");
        assertThat(fieldErrors(problem)).as("errors[] in %s", response).containsExactlyInAnyOrder(expected);
        return problem;
    }

    /**
     * Alle Feldfehler als {@code feld:code}; prüft dabei, dass jeder Eintrag {@code field}, {@code code} und
     * {@code message} hat.
     */
    public static List<String> fieldErrors(JsonNode problem) {
        JsonNode errors = problem.path("errors");
        assertThat(errors.isArray())
                .as("errors[] ist eine Liste in %s", problem)
                .isTrue();
        List<String> result = new ArrayList<>();
        for (JsonNode error : errors) {
            assertThat(error.path("field").asString()).as("field in %s", error).isNotBlank();
            assertThat(error.path("code").asString()).as("code in %s", error).isNotBlank();
            assertThat(error.path("message").asString())
                    .as("message in %s", error)
                    .isNotBlank();
            result.add(error.path("field").asString() + ":" + error.path("code").asString());
        }
        return result;
    }
}
