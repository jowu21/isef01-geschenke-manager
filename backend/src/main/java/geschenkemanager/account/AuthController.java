// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import geschenkemanager.common.ApiException;
import geschenkemanager.common.ProblemCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Anmelden und Abmelden ({@code /auth/*} in {@code openapi.yaml}).
 *
 * <p>Dass ein gültiges CSRF-Token mitkommt und dass man für das Abmelden angemeldet sein muss, prüft Spring Security
 * schon vor dem Aufruf dieser Methoden ({@link SecurityConfiguration}). Hier steht, was beim Anmelden selbst geschieht.
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttempts loginAttempts;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    /** Hash eines Passworts, das niemand kennt; damit dauert die Prüfung bei unbekanntem Benutzer gleich lang. */
    private final String unknownUserHash;

    AuthController(
            AccountRepository accounts,
            PasswordEncoder passwordEncoder,
            LoginAttempts loginAttempts,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /** Setzt das Cookie {@code XSRF-TOKEN}, das die SPA bei jeder ändernden Anfrage als Header zurückschickt. */
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(HttpServletRequest request, HttpServletResponse response) {
        newCsrfToken(request, response);
    }

    /**
     * Meldet an. Unbekannter Benutzer und falsches Passwort führen zur selben Antwort, damit sich nicht herausfinden
     * lässt, welche Benutzernamen es gibt.
     */
    @PostMapping("/login")
    AccountResponse login(
            @Valid @RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        // Versuche für denselben Benutzernamen laufen nacheinander: Sonst kämen viele gleichzeitige Versuche alle an
        // der Sperre vorbei, bevor der erste als Fehlversuch gezählt ist.
        // Adresse des Clients: hinter dem Proxy die aus X-Forwarded-For (server.forward-headers-strategy).
        String address = request.getRemoteAddr();
        Account account = loginAttempts.oneAtATime(login.username(), () -> checkPassword(login, address));

        // Neue Sitzung mit neuer Kennung: Eine Kennung von vor der Anmeldung (auch eine untergeschobene) gilt nicht
        // weiter.
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        request.getSession(true);
        AccountPrincipal principal = new AccountPrincipal(account.id());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        newCsrfToken(request, response);
        return AccountResponse.of(account);
    }

    /** Prüft Sperre und Passwort; gibt das Konto zurück oder bricht mit 429 bzw. 401 ab. */
    private Account checkPassword(LoginRequest login, String address) {
        OptionalLong locked = loginAttempts.secondsLocked(login.username(), address);
        if (locked.isPresent()) {
            throw ApiException.retryAfter(ProblemCode.TOO_MANY_ATTEMPTS, locked.getAsLong());
        }
        Optional<Account> account = accounts.findByUsername(login.username());
        String hash = account.map(Account::passwordHash).orElse(unknownUserHash);
        boolean passwordMatches = passwordEncoder.matches(login.password(), hash);
        if (account.isEmpty() || !passwordMatches) {
            loginAttempts.failed(login.username(), address);
            throw ApiException.of(ProblemCode.BAD_CREDENTIALS);
        }
        loginAttempts.succeeded(login.username());
        return account.get();
    }

    /** Beendet diese Sitzung; andere Sitzungen desselben Kontos bleiben bestehen. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        newCsrfToken(request, response);
    }

    /**
     * Erzeugt ein neues CSRF-Token und setzt es als Cookie. Der Server merkt sich das Token nicht; er vergleicht bei
     * jeder ändernden Anfrage nur Cookie und Header. Ein altes Token im Header passt deshalb nicht mehr, sobald der
     * Browser das neue Cookie hat.
     */
    private void newCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken token = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(token, request, response);
    }
}
