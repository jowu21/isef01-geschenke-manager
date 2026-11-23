// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import static geschenkemanager.testsupport.ProblemAssertions.assertFieldError;
import static org.assertj.core.api.Assertions.assertThat;

import geschenkemanager.testsupport.IntegrationTest;
import geschenkemanager.testsupport.LoggedInApiTestBase;
import geschenkemanager.testsupport.TestEndpoints;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Eingabefehler kommen als 400 {@code VALIDATION_FAILED} mit {@code errors[]} je Feld (Schema {@code Problem} in
 * {@code openapi.yaml}). Geprüft am Test-Endpunkt {@link TestEndpoints#ECHO}, dessen Eingabe mit Annotationen geprüft
 * wird wie beim Login.
 *
 * <ul>
 *   <li>{@code @NotBlank} → {@code REQUIRED}, {@code @Size(max)} → {@code TOO_LONG}.
 *   <li>Falscher Typ oder falsches Format eines Feldes → {@code MALFORMED}. Die Typprüfung ist streng: Der Server
 *       wandelt nichts stillschweigend um (kein Text als Zahl, keine Zahl als Text, keine Kommazahl als Ganzzahl).
 *   <li>Listen mit Index im Feldnamen ({@code refs[1]}).
 * </ul>
 *
 * <p>Feldpfade in verschachtelten Objekten und mehrere Fehler zugleich prüfen die Personen-Tests am echten Endpunkt.
 */
@IntegrationTest
@DisplayName("Fehlerformat: Eingabefehler je Feld (VALIDATION_FAILED)")
class ValidationErrorTest extends LoggedInApiTestBase {

    static final String ECHO = TestEndpoints.ECHO;

    // ---------------------------------------------------------------- Pflichtfeld und Länge

    @Test
    @DisplayName("Vertrag Problem REQUIRED: Pflichtfeld nur Leerzeichen")
    void blankRequiredField() {
        assertFieldError(api.post(ECHO, Map.of("name", "   ")), "name", "REQUIRED");
    }

    @Test
    @DisplayName("Vertrag Problem TOO_LONG: Text länger als erlaubt (@Size max)")
    void tooLong() {
        assertFieldError(api.post(ECHO, Map.of("name", "x".repeat(21))), "name", "TOO_LONG");
    }

    @Test
    @DisplayName("Vertrag Problem, Grenzwert: genau maximale Länge ist erlaubt")
    void exactlyMaxLengthIsAccepted() {
        assertThat(api.post(ECHO, Map.of("name", "x".repeat(20))).status()).isEqualTo(200);
    }

    // ---------------------------------------------------------------- Typ und Format (MALFORMED)

    @Test
    @DisplayName("Vertrag Problem MALFORMED: Datum nicht als YYYY-MM-DD")
    void malformedDate() {
        assertFieldError(api.post(ECHO, "{\"name\": \"Anna\", \"date\": \"21.11.2026\"}"), "date", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED, streng: Zahl als Text (\"5\") wird nicht umgewandelt")
    void numberAsTextIsRejected() {
        assertFieldError(api.post(ECHO, "{\"name\": \"Anna\", \"rating\": \"5\"}"), "rating", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED, streng: Kommazahl (3.7) für ein Ganzzahlfeld wird nicht abgeschnitten")
    void decimalForIntegerIsRejected() {
        assertFieldError(api.post(ECHO, "{\"name\": \"Anna\", \"rating\": 3.7}"), "rating", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED, streng: Zahl (123) für ein Textfeld wird nicht umgewandelt")
    void numberForTextIsRejected() {
        assertFieldError(api.post(ECHO, "{\"name\": 123}"), "name", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED: keine gültige UUID im Body")
    void malformedUuidInBody() {
        assertFieldError(api.post(ECHO, "{\"name\": \"Anna\", \"ref\": \"abc\"}"), "ref", "MALFORMED");
    }

    @Test
    @DisplayName("Vertrag Problem MALFORMED, Liste: ungültiger Eintrag heißt refs[1]")
    void listElementPath() {
        assertFieldError(
                api.post(ECHO, "{\"name\": \"Anna\", \"refs\": [\"3f6c2b1e-7a4d-4c1b-9e2f-5d8a7b6c4e3f\", \"abc\"]}"),
                "refs[1]",
                "MALFORMED");
    }
}
