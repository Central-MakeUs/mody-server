package cmc.mody.admin.application;

import cmc.mody.admin.application.dto.AdminAnnouncementDelivery;
import cmc.mody.notification.application.PushNotificationClient;
import cmc.mody.notification.application.PushNotificationResult;
import cmc.mody.notification.domain.Notification;
import cmc.mody.notification.domain.NotificationType;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 공지 푸시를 실제로 보낸다. 알림 목록에 남기지 않도록 저장하지 않는 {@link Notification}을 만들어 FCM으로 보낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAnnouncementDispatcher {
    private static final int MAX_ERROR = 500;
    private final NamedParameterJdbcTemplate jdbc;
    private final PushNotificationClient push;

    @Async("notificationExecutor")
    public void dispatch(AdminAnnouncementDelivery delivery) {
        long announcementId = delivery.announcementId();
        markSending(announcementId);
        try {
            List<String> tokens = jdbc.queryForList(delivery.tokenQuery(), delivery.targetParams(), String.class);
            PushNotificationResult result = tokens.isEmpty() ? PushNotificationResult.empty()
                : push.send(toMessage(delivery), tokens);
            disableInvalidTokens(result);
            jdbc.update("UPDATE admin_announcement SET token_count = :tokens WHERE id = :id",
                new MapSqlParameterSource("tokens", tokens.size()).addValue("id", announcementId));
            markSent(announcementId, result.invalidTokens().size());
        } catch (RuntimeException exception) {
            log.warn("admin announcement push failed id={}", announcementId, exception);
            markFailed(announcementId, String.valueOf(exception.getMessage()));
        }
    }

    /** 공지는 알림 목록에 저장하지 않고 푸시 메시지로만 쓴다. */
    private static Notification toMessage(AdminAnnouncementDelivery delivery) {
        return new Notification(delivery.announcementId(), null, NotificationType.ADMIN_ANNOUNCEMENT,
            delivery.title(), delivery.content(), null, "ANNOUNCEMENT", delivery.announcementId(), null,
            LocalDateTime.now(), 0, null);
    }

    private void disableInvalidTokens(PushNotificationResult result) {
        if (!result.hasInvalidTokens()) {
            return;
        }
        jdbc.update("""
            UPDATE member_push_token SET enabled = FALSE, updated_at = :now
            WHERE fcm_token IN (:tokens) AND deleted_at IS NULL
            """, new MapSqlParameterSource("tokens", result.invalidTokens())
            .addValue("now", LocalDateTime.now()));
    }

    private void markSending(long id) {
        updateStatus(id, new StatusChange("SENDING", null, 0, null));
    }

    private void markSent(long id, int invalidTokenCount) {
        updateStatus(id, new StatusChange("SENT", null, invalidTokenCount, LocalDateTime.now()));
    }

    private void markFailed(long id, String error) {
        String truncated = error.substring(0, Math.min(error.length(), MAX_ERROR));
        updateStatus(id, new StatusChange("FAILED", truncated, 0, LocalDateTime.now()));
    }

    private void updateStatus(long id, StatusChange change) {
        jdbc.update("""
            UPDATE admin_announcement SET send_status = :status, error_message = :error,
                invalid_token_count = :invalid, completed_at = :completedAt
            WHERE id = :id
            """, new MapSqlParameterSource().addValue("status", change.status()).addValue("error", change.error())
            .addValue("invalid", change.invalidTokenCount()).addValue("completedAt", change.completedAt())
            .addValue("id", id));
    }

    private record StatusChange(String status, String error, int invalidTokenCount, LocalDateTime completedAt) { }
}
