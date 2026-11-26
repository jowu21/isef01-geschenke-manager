// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.notification;

import geschenkemanager.account.AccountPrincipal;
import geschenkemanager.common.Items;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Benachrichtigungen des eigenen Kontos ({@code /notifications} in {@code openapi.yaml}). */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    /**
     * Antwort von {@code GET /notifications/unread-count}.
     *
     * @param count Anzahl der sichtbaren, ungelesenen Meldungen
     */
    record UnreadCount(int count) {}

    private final NotificationService notifications;

    NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    Items<Notification> list(@AuthenticationPrincipal AccountPrincipal principal) {
        return new Items<>(notifications.list(principal.accountId()));
    }

    @GetMapping("/unread-count")
    UnreadCount unreadCount(@AuthenticationPrincipal AccountPrincipal principal) {
        return new UnreadCount(notifications.unreadCount(principal.accountId()));
    }

    @PostMapping("/{notificationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID notificationId) {
        notifications.markRead(principal.accountId(), notificationId);
    }
}
