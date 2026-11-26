// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.account.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gesamtliste des eigenen Kontos ({@code /gift-list} in {@code openapi.yaml}). */
@RestController
@RequestMapping("/gift-list")
public class GiftListController {

    private final GiftListService giftLists;

    GiftListController(GiftListService giftLists) {
        this.giftLists = giftLists;
    }

    @GetMapping
    GiftList giftList(@AuthenticationPrincipal AccountPrincipal principal) {
        return giftLists.giftList(principal.accountId());
    }
}
