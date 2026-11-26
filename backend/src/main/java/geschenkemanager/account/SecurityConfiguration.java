// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import geschenkemanager.common.ProblemCode;
import geschenkemanager.common.ProblemWriter;
import geschenkemanager.common.WebConfiguration;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/**
 * Regeln für den Zugang (R.4, QZ-09): Ohne Anmeldung gehen nur {@code GET /auth/csrf}, {@code POST /auth/login} und
 * die Teilen-Links unter {@code /public}. Jede ändernde Anfrage braucht ein gültiges CSRF-Token.
 *
 * <p>Spring Security prüft jede Anfrage in dieser Reihenfolge, bevor ein Controller sie sieht: zuerst das CSRF-Token
 * (sonst 403 {@code CSRF_INVALID}), dann die Anmeldung (sonst 401 {@code NOT_AUTHENTICATED}). Anmelden und Abmelden
 * selbst stehen im {@link AuthController}.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    private static final String API = WebConfiguration.API_PREFIX;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository,
            ProblemWriter problems,
            AccountRepository accounts)
            throws Exception {
        http.authorizeHttpRequests(requests -> requests
                        // interne Weiterleitung an die Fehlerseite; die ursprüngliche Anfrage wurde schon geprüft
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(API + "/auth/csrf", API + "/auth/login")
                        .permitAll()
                        // Teilen-Links: ohne Anmeldung lesbar. Eine unbekannte Adresse ist dort 404 statt 401.
                        .requestMatchers(WebConfiguration.PUBLIC_PATHS)
                        .permitAll()
                        // alles andere nur angemeldet, auch unbekannte Adressen (verrät nicht, was es gibt)
                        .anyRequest()
                        .authenticated())
                // Das Token steht im Cookie XSRF-TOKEN; die SPA schickt denselben Wert im Header X-XSRF-TOKEN zurück.
                // Eine fremde Seite kann das Cookie nicht lesen und den Header deshalb nicht setzen.
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                // Wer angemeldet ist, steht in der Sitzung (Cookie GM_SESSION).
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                // Sitzungen eines gelöschten oder gesperrten Kontos enden hier, nach der Prüfung des CSRF-Tokens.
                .addFilterAfter(new ActiveAccountFilter(accounts), CsrfFilter.class)
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, ex) ->
                                problems.write(request, response, ProblemCode.NOT_AUTHENTICATED))
                        // Verweigert wird hier nur wegen des CSRF-Tokens; Rollen oder andere Verbote gibt es nicht.
                        // Käme doch etwas anderes, fiele es als unerwarteter Fehler auf.
                        .accessDeniedHandler((request, response, ex) -> problems.write(
                                request,
                                response,
                                ex instanceof CsrfException ? ProblemCode.CSRF_INVALID : ProblemCode.INTERNAL_ERROR)))
                // Anmeldung und Abmeldung macht der AuthController; die fertige Abmeldung von Spring Security ist
                // abgeschaltet, und nach einem 401 merkt sich der Server die Adresse nicht für eine Weiterleitung.
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable());
        return http.build();
    }

    /** Legt den angemeldeten Benutzer in der Sitzung ab und liest ihn bei der nächsten Anfrage von dort. */
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Das CSRF-Token im Cookie {@code XSRF-TOKEN}; nicht HttpOnly, weil die SPA es lesen muss. */
    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    /** Passwörter werden als gesalzener Argon2id-Hash gespeichert und geprüft (QZ-09). */
    @Bean
    PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}
