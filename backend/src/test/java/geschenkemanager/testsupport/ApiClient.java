// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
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
 *   <li>Er schickt bei jeder Anfrage {@code X-Forwarded-For} mit, so wie Caddy die Adresse des Browsers weitergibt
 *       (außer nach {@link #withoutForwardedFor()}).
 * </ul>
 *
 * <p>Jeder neue {@code ApiClient} ist ein „frischer Browser“ ohne Cookies; zwei Konten nutzen zwei Clients.
 *
 * <p><b>Adresse des Clients:</b> Am Server steht die Anwendung hinter dem Reverse-Proxy Caddy; die Verbindung kommt von
 * einer internen Adresse, die Adresse des Browsers steht in {@code X-Forwarded-For}. Die Tests sprechen die Anwendung
 * über 127.0.0.1 bzw. ::1 an, also ebenfalls von einer internen Adresse. Jeder neue {@code ApiClient} bekommt deshalb
 * eine eigene, eindeutige Adresse aus dem Bereich 198.18.0.0/15 (für Tests reserviert, RFC 2544), fortlaufend über
 * {@link #newAddress()}. So sperren die vielen Fehlversuche der Tests nicht gemeinsam eine Adresse (Sperre je
 * Client-Adresse, QZ-09), und auch Tests, die die {@link TestClock} zurückstellen, treffen nie auf Zähler eines früheren
 * Tests. Mit {@link #fromAddress(String)} teilen sich mehrere Clients gezielt eine Adresse („mehrere Browser hinter
 * demselben Anschluss“); {@link #withoutForwardedFor()} lässt den Header ganz weg.
 *
 * <p><b>HTTPS hinter dem Proxy:</b> {@link #viaHttps()} sendet {@code X-Forwarded-Proto: https}, als hätte der Browser
 * mit Caddy über HTTPS gesprochen. Dann schickt der Client auch Cookies mit dem Attribut {@code Secure} zurück, wie es
 * ein Browser über HTTPS tut; ohne diesen Modus würde {@code java.net.CookieManager} sie über http zurückhalten.
 */
public final class ApiClient {

    /** Gemeinsamer Anfang aller API-Adressen ({@code servers} in {@code openapi.yaml}). */
    public static final String API = "/api/v1";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Größe des Adressbereichs 198.18.0.0/15. */
    private static final int ADDRESS_RANGE = 1 << 17;

    /** Fortlaufende Nummer für {@link #newAddress()}; gemeinsam für alle Clients dieser JVM. */
    private static final AtomicInteger NEXT_ADDRESS = new AtomicInteger(1);

    private final URI base;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient http;
    private CsrfMode csrfMode = CsrfMode.FROM_COOKIE;
    private String fixedCsrfToken;
    private String address = newAddress();
    private boolean forwardedFor = true;
    private boolean https;

    public ApiClient(int port) {
        this.base = URI.create("http://localhost:" + port);
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .cookieHandler(new ProxyAwareCookies())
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

    // ---------------------------------------------------------------- Dateien (Bilder)

    /**
     * {@code PUT} mit {@code multipart/form-data} und genau einem Teil {@code file}, wie ein Formular im Browser
     * ({@code putGiftImage}). Der Body hat eine feste Länge ({@code Content-Length}), wie beim Browser.
     */
    public ApiResponse putFile(String path, String filename, String contentType, byte[] content) {
        return putMultipart(path, "file", filename, contentType, content);
    }

    /** Wie {@link #putFile}, aber mit frei wählbarem Namen des Teils (z. B. ein falscher Name statt {@code file}). */
    public ApiResponse putMultipart(String path, String partName, String filename, String contentType, byte[] content) {
        String boundary = "----GeschenkeTest" + Long.toHexString(System.nanoTime());
        byte[] head = ("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"" + partName + "\"; filename=\"" + filename + "\"\r\n"
                        + "Content-Type: " + contentType + "\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8);
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[head.length + content.length + tail.length];
        System.arraycopy(head, 0, body, 0, head.length);
        System.arraycopy(content, 0, body, head.length, content.length);
        System.arraycopy(tail, 0, body, head.length + content.length, tail.length);
        HttpRequest.Builder builder =
                withCsrf(request(path)).header("Content-Type", "multipart/form-data; boundary=" + boundary);
        return send(builder.method("PUT", BodyPublishers.ofByteArray(body)));
    }

    /**
     * {@code GET} eines Bildes wie ein {@code <img>} im Browser ({@code Accept} wie bei Chrome: {@code image/webp},
     * andere Bildformate und zuletzt jeder Typ); der Body bleibt als Bytes erhalten.
     */
    public BinaryResponse getImage(String path) {
        HttpRequest.Builder builder = request(path)
                .setHeader("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                .GET();
        try {
            var response = http.send(builder.build(), BodyHandlers.ofByteArray());
            return new BinaryResponse(response.statusCode(), response.headers(), response.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- Anmeldung wie die SPA

    /** {@code GET /auth/csrf}: holt das Cookie {@code XSRF-TOKEN}. */
    public ApiResponse fetchCsrf() {
        return get(API + "/auth/csrf");
    }

    /**
     * Meldet an wie die SPA: holt bei Bedarf zuerst das CSRF-Cookie, dann {@code POST /auth/login}. Gibt die Antwort des
     * Logins zurück; der Test prüft selbst, ob sie 200 ist. Nach {@link #useCsrfToken(String)} oder
     * {@link #useNoCsrfToken()} holt er kein Cookie, damit Tests genau den gewünschten Fall bauen können.
     */
    public ApiResponse login(String username, String password) {
        if (csrfMode == CsrfMode.FROM_COOKIE && cookie("XSRF-TOKEN").isEmpty()) {
            fetchCsrf();
        }
        Map<String, String> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        return post(API + "/auth/login", body);
    }

    /** Meldet ein Testkonto an. */
    public ApiResponse login(TestAccounts.Account account) {
        return login(account.username(), account.password());
    }

    /** {@code POST /auth/logout}. */
    public ApiResponse logout() {
        return post(API + "/auth/logout");
    }

    // ---------------------------------------------------------------- CSRF-Header gezielt steuern

    /**
     * Ab jetzt immer diesen Wert als {@code X-XSRF-TOKEN} senden, unabhängig vom Cookie (z. B. ein falsches oder ein
     * veraltetes Token).
     */
    public ApiClient useCsrfToken(String token) {
        this.csrfMode = CsrfMode.FIXED;
        this.fixedCsrfToken = token;
        return this;
    }

    /** Ab jetzt keinen {@code X-XSRF-TOKEN}-Header senden. */
    public ApiClient useNoCsrfToken() {
        this.csrfMode = CsrfMode.NONE;
        return this;
    }

    /** Zurück zum Normalfall: Header aus dem aktuellen Cookie, wie die SPA. */
    public ApiClient useCsrfCookie() {
        this.csrfMode = CsrfMode.FROM_COOKIE;
        return this;
    }

    // ---------------------------------------------------------------- Adresse und HTTPS hinter dem Proxy

    /**
     * Eine neue, in dieser JVM eindeutige Adresse aus 198.18.0.0/15, z. B. für einen Test, der mehrere Clients mit
     * {@link #fromAddress(String)} von derselben Adresse kommen lässt.
     */
    public static String newAddress() {
        int n = Math.floorMod(NEXT_ADDRESS.getAndIncrement(), ADDRESS_RANGE);
        return "198." + (18 + (n >> 16)) + "." + ((n >> 8) & 0xFF) + "." + (n & 0xFF);
    }

    /** Ab jetzt diese Adresse als {@code X-Forwarded-For} senden (statt der eigenen aus {@link #newAddress()}). */
    public ApiClient fromAddress(String ip) {
        this.address = ip;
        return this;
    }

    /** Adresse, die dieser Client als {@code X-Forwarded-For} sendet. */
    public String address() {
        return address;
    }

    /**
     * Ab jetzt <b>keinen</b> {@code X-Forwarded-For}-Header senden, wie ein Aufruf ohne Proxy davor. Dann gilt die
     * Adresse der Verbindung selbst (127.0.0.1 bzw. ::1), und die teilen sich alle Clients ohne den Header: Ein Test
     * damit darf diese Adresse nicht für andere Tests gesperrt zurücklassen.
     */
    public ApiClient withoutForwardedFor() {
        this.forwardedFor = false;
        return this;
    }

    /**
     * Ab jetzt so tun, als käme die Anfrage über HTTPS bei Caddy an: Header {@code X-Forwarded-Proto: https}, und Cookies
     * mit {@code Secure} werden mitgeschickt wie im Browser.
     */
    public ApiClient viaHttps() {
        this.https = true;
        return this;
    }

    // ---------------------------------------------------------------- Cookies

    /** Aktueller Wert eines Cookies, falls gesetzt. */
    public Optional<String> cookie(String name) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals(name))
                .map(HttpCookie::getValue)
                .findFirst();
    }

    /**
     * Setzt ein Cookie von Hand, z. B. eine alte Session-ID in einem neuen Client („jemand hat das Cookie kopiert“).
     */
    public void setCookie(String name, String value) {
        HttpCookie cookie = new HttpCookie(name, value);
        cookie.setPath("/");
        cookie.setVersion(0);
        cookies.getCookieStore().add(base, cookie);
    }

    // ---------------------------------------------------------------- intern

    private ApiResponse sendJson(String method, String path, Object body) {
        String json = body instanceof String s ? s : JSON.writeValueAsString(body);
        HttpRequest.Builder builder = withCsrf(request(path)).header("Content-Type", "application/json");
        return send(builder.method(method, BodyPublishers.ofString(json)));
    }

    private HttpRequest.Builder request(String path) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(base.resolve(path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json, application/problem+json");
        if (forwardedFor) {
            builder.header("X-Forwarded-For", address);
        }
        if (https) {
            builder.header("X-Forwarded-Proto", "https");
        }
        return builder;
    }

    /**
     * Cookies wie im Browser hinter Caddy: Im Modus {@link #viaHttps()} spricht der „Browser“ HTTPS mit dem Proxy und
     * schickt deshalb auch Cookies mit {@code Secure}. Der {@link CookieManager} entscheidet das am Schema der Adresse;
     * deshalb fragt dieser Handler ihn dann mit der https-Fassung der Adresse.
     */
    private final class ProxyAwareCookies extends CookieHandler {

        @Override
        public Map<String, List<String>> get(URI uri, Map<String, List<String>> requestHeaders) throws IOException {
            URI asSeenByBrowser = https ? URI.create(uri.toString().replaceFirst("^http:", "https:")) : uri;
            return cookies.get(asSeenByBrowser, requestHeaders);
        }

        @Override
        public void put(URI uri, Map<String, List<String>> responseHeaders) throws IOException {
            cookies.put(uri, responseHeaders);
        }
    }

    private HttpRequest.Builder withCsrf(HttpRequest.Builder builder) {
        switch (csrfMode) {
            case FROM_COOKIE -> cookie("XSRF-TOKEN").ifPresent(token -> builder.header("X-XSRF-TOKEN", token));
            case FIXED -> builder.header("X-XSRF-TOKEN", fixedCsrfToken);
            case NONE -> {}
        }
        return builder;
    }

    private enum CsrfMode {
        FROM_COOKIE,
        FIXED,
        NONE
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
