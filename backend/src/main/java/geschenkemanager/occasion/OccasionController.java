// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.occasion;

import geschenkemanager.account.AccountPrincipal;
import geschenkemanager.common.Items;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Anlässe des eigenen Kontos ({@code /occasions} in {@code openapi.yaml}); vorerst die festen Anlässe (E3.1). */
@RestController
@RequestMapping("/occasions")
public class OccasionController {

    private final OccasionRepository occasions;
    private final Clock clock;

    OccasionController(OccasionRepository occasions, Clock clock) {
        this.occasions = occasions;
        this.clock = clock;
    }

    /** Geburtstag und Weihnachten mit den zugewiesenen Personen (E3.3). */
    @GetMapping
    Items<OccasionResponse> list(@AuthenticationPrincipal AccountPrincipal principal) {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<UUID>> personIds = occasions.personIdsByOccasion(principal.accountId());
        return new Items<>(occasions.findByAccount(principal.accountId()).stream()
                .map(occasion -> OccasionResponse.of(occasion, today, personIds.getOrDefault(occasion.id(), List.of())))
                .toList());
    }
}
