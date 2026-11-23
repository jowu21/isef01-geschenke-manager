// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.common;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.type.LogicalType;

/**
 * Einstellungen für das Lesen von JSON (Bibliothek Jackson).
 *
 * <p>Die Typen im Vertrag ({@code openapi.yaml}) gelten streng: Der Server wandelt nichts stillschweigend um. Ohne
 * diese Einstellungen würde Jackson {@code "5"} als Zahl 5, {@code 3.7} als 3 und {@code 123} als Text
 * {@code "123"} annehmen; so wird daraus ein Feldfehler {@code MALFORMED}.
 */
@Configuration(proxyBeanMethods = false)
public class JsonConfiguration {

    @Bean
    JsonMapperBuilderCustomizer strictTypes() {
        return builder -> builder
                // Text wird nicht als Zahl oder Wahrheitswert gelesen
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                // Kommazahl wird nicht zur Ganzzahl abgeschnitten
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                // Zahl wird nicht als Wert einer Aufzählung gelesen (1 wäre sonst der zweite Wert)
                .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                // Zahl oder Wahrheitswert wird nicht als Text gelesen
                .withCoercionConfig(
                        LogicalType.Textual,
                        config -> config.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
