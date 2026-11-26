// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import geschenkemanager.GeschenkeManagerApplication;
import java.util.function.Predicate;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Einstellungen für Spring MVC.
 *
 * <p>Alle Adressen der API beginnen mit {@code /api/v1} ({@code servers} in {@code openapi.yaml}). Das Präfix wird hier
 * einmal für alle Controller der Anwendung gesetzt; die Controller selbst nennen nur den Teil danach, so wie er im
 * Vertrag steht (z. B. {@code /persons}). Ausgenommen ist die Fehlerseite {@code /error}, an die der Server intern
 * weiterleitet.
 */
@Configuration(proxyBeanMethods = false)
public class WebConfiguration implements WebMvcConfigurer {

    /** Gemeinsamer Anfang aller API-Adressen. */
    public static final String API_PREFIX = "/api/v1";

    /**
     * Muster für alle Adressen, die ohne Anmeldung erreichbar sind (Teilen-Links). Die Freigabe in Spring Security und
     * der Filter für Header und Begrenzung der Abrufe verwenden dasselbe Muster, damit beide dieselben Anfragen meinen.
     */
    public static final String PUBLIC_PATHS = API_PREFIX + "/public/**";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        String basePackage = GeschenkeManagerApplication.class.getPackageName();
        Predicate<Class<?>> errorPage = ErrorController.class::isAssignableFrom;
        configurer.addPathPrefix(
                API_PREFIX, HandlerTypePredicate.forBasePackage(basePackage).and(errorPage.negate()));
    }
}
