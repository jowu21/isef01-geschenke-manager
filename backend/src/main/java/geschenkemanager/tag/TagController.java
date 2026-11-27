// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.tag;

import geschenkemanager.common.Items;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Die Standard-Tags ({@code /tags} in {@code openapi.yaml}, E12.3). Nur lesen: Eigene Tags gibt es nicht (E12.7 ist
 * COULD und nicht umgesetzt).
 */
@RestController
public class TagController {

    private final TagRepository tags;

    TagController(TagRepository tags) {
        this.tags = tags;
    }

    /** Alle Tags, für jedes Konto dieselben und immer in derselben Reihenfolge. */
    @GetMapping("/tags")
    Items<Tag> list() {
        return new Items<>(tags.findAll());
    }
}
