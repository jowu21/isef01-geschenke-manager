// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kleiner HTTP-Client für die API-Tests, der sich verhält wie die Single-Page-App im Browser.
 *
 * <ul>
 *   <li>Er merkt sich Cookies (Sitzung {@code GM_SESSION}, {@code XSRF-TOKEN}) und schickt sie mit.
 *   <li>Bei ändernden Anfragen ({@code POST}, {@code PUT}, {@code DELETE}) setzt er den Header {@code X-XSRF-TOKEN}
 *       aus dem aktuellen Cookie, wie es {@code openapi.yaml} verlangt – sofern das Cookie vorhanden ist.
 *   <li>Er folgt keinen Weiterleitungen, damit Tests den tatsächlichen Status sehen.
 *   <li>Er spricht HTTP/1.1 wie der Browser hinter Caddy, ohne Versuch eines Wechsels auf HTTP/2.
 * </ul>
 *
 * <p>Jeder neue {@code ApiClient} ist ein „frischer Browser“ ohne Cookies; zwei Konten nutzen zwei Clients.
 */
public final class ApiClient {

    /** Gemeinsamer Anfang aller API-Adressen ({@code servers} in {@code openapi.yaml}). */
    public static final String API = "/api/v1";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final URI base;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient http;

    public ApiClient(int port) {
        this.base = URI.create("http://localhost:" + port);
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    // ---------------------------------------------------------------- Anfragen mit JSON

    public ApiResponse get(String path) {
        return send(request(path).GET());
    }

    /**
     * POST mit JSON-Body. Ein {@code String} wird <b>unverändert</b> als Body gesendet (für Fälle, die sich mit
     * Java-Objekten nicht bauen lassen, z. B. ein Datum im falschen Format); alles andere wird als JSON geschrieben.
     */
    public ApiResponse post(String path, Object body) {
        return sendJson("POST", path, body);
    }

    /** PUT mit JSON-Body; ein {@code String} wird wie bei {@link #post(String, Object)} unverändert gesendet. */
    public ApiResponse put(String path, Object body) {
        return sendJson("PUT", path, body);
    }

    public ApiResponse delete(String path) {
        return send(withCsrf(request(path)).DELETE());
    }

    /** POST ohne Body (z. B. Logout, Aktionen ohne Eingabe). */
    public ApiResponse post(String path) {
        return send(withCsrf(request(path)).POST(BodyPublishers.noBody()));
    }

    // ---------------------------------------------------------------- Rohanfragen für Fehlerfälle

    /**
     * Anfrage mit beliebigem Body und Content-Type, z. B. kaputtes JSON. {@code contentType} {@code null} = kein
     * Content-Type-Header; {@code body} {@code null} = kein Body.
     */
    public ApiResponse raw(String method, String path, String contentType, String body) {
        HttpRequest.Builder builder = withCsrf(request(path));
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        BodyPublisher publisher = body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body);
        return send(builder.method(method, publisher));
    }

    // ---------------------------------------------------------------- Cookies

    /** Aktueller Wert eines Cookies, falls gesetzt. */
    public Optional<String> cookie(String name) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals(name))
                .map(HttpCookie::getValue)
                .findFirst();
    }

    // ---------------------------------------------------------------- intern

    private ApiResponse sendJson(String method, String path, Object body) {
        String json = body instanceof String s ? s : JSON.writeValueAsString(body);
        HttpRequest.Builder builder = withCsrf(request(path)).header("Content-Type", "application/json");
        return send(builder.method(method, BodyPublishers.ofString(json)));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(base.resolve(path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json, application/problem+json");
    }

    private HttpRequest.Builder withCsrf(HttpRequest.Builder builder) {
        cookie("XSRF-TOKEN").ifPresent(token -> builder.header("X-XSRF-TOKEN", token));
        return builder;
    }

    private ApiResponse send(HttpRequest.Builder builder) {
        try {
            var response = http.send(builder.build(), BodyHandlers.ofString());
            return new ApiResponse(response.statusCode(), response.headers(), response.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
