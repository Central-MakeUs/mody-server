package cmc.mody.notification.domain;

import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "notification",
        indexes = {
                @Index(
                        name = "idx_notification_receiver_status",
                        columnList = "receiver_member_id, notification_status"
                ),
                @Index(name = "idx_notification_receiver_created", columnList = "receiver_member_id, created_at"),
                @Index(
                        name = "idx_notification_dispatch",
                        columnList = "delivery_status, scheduled_at, next_retry_at, picked_by"
                ),
                @Index(name = "uk_notification_dedupe", columnList = "dedupe_key", unique = true)
        }
)
public class Notification extends BaseEntity {
    @Column(name = "receiver_member_id", nullable = false)
    private Long receiverMemberId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 30)
    private NotificationType notificationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_status", nullable = false, length = 20)
    private NotificationStatus notificationStatus = NotificationStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 20)
    private NotificationDeliveryStatus deliveryStatus = NotificationDeliveryStatus.PENDING;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(name = "image_key", length = 500)
    private String imageKey;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "link", length = 300)
    private String link;

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "picked_by", length = 100)
    private String pickedBy;

    @Column(name = "picked_at")
    private LocalDateTime pickedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "max_retry", nullable = false)
    private int maxRetry = 3;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "dedupe_key", length = 200)
    private String dedupeKey;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    /** 보낼 시각은 호출한 쪽이 정한다(docs/policy/clean-code.md 1.5). */
    public Notification(
        Long id,
        Long receiverMemberId,
        NotificationType notificationType,
        String title,
        String content,
        LocalDateTime scheduledAt
    ) {
        super(id);
        this.receiverMemberId = receiverMemberId;
        this.notificationType = notificationType;
        this.title = title;
        this.content = content;
        this.scheduledAt = scheduledAt;
    }

    public Notification(
        Long id,
        Long receiverMemberId,
        NotificationType notificationType,
        String title,
        String content,
        String imageKey,
        String referenceType,
        Long referenceId,
        String link,
        LocalDateTime scheduledAt,
        int maxRetry,
        String dedupeKey
    ) {
        this(id, receiverMemberId, notificationType, title, content, scheduledAt);
        this.imageKey = imageKey;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.link = link;
        this.maxRetry = maxRetry;
        this.dedupeKey = dedupeKey;
    }

    public Notification(
        Long id,
        Long receiverMemberId,
        NotificationType notificationType,
        String title,
        String content,
        String imageKey,
        String referenceType,
        Long referenceId,
        LocalDateTime scheduledAt,
        int maxRetry,
        String dedupeKey
    ) {
        this(
            id,
            receiverMemberId,
            notificationType,
            title,
            content,
            imageKey,
            referenceType,
            referenceId,
            null,
            scheduledAt,
            maxRetry,
            dedupeKey
        );
    }

    public void markAsRead(LocalDateTime readAt) {
        if (notificationStatus == NotificationStatus.READ) {
            return;
        }
        this.notificationStatus = NotificationStatus.READ;
        this.readAt = readAt;
    }

    public boolean isRead() {
        return readAt != null || notificationStatus == NotificationStatus.READ;
    }

    public boolean isReceivedBy(Long memberId) {
        return receiverMemberId != null && receiverMemberId.equals(memberId);
    }

    public boolean isProcessing() {
        return deliveryStatus == NotificationDeliveryStatus.PROCESSING;
    }

    public boolean isDeliveryFailed() {
        return deliveryStatus == NotificationDeliveryStatus.FAILED;
    }

    /** 발송 실패를 기록한다. 재시도 횟수가 남았으면 다시 대기시키고, 없으면 최종 실패로 둔다. */
    public void failDelivery(String lastError, LocalDateTime failedAt) {
        if (canRetry()) {
            reschedule(nextRetryAt(failedAt), lastError);
            return;
        }
        markFailed(lastError);
    }

    public void markProcessing(String pickedBy, LocalDateTime pickedAt) {
        this.deliveryStatus = NotificationDeliveryStatus.PROCESSING;
        this.pickedBy = pickedBy;
        this.pickedAt = pickedAt;
        this.lastError = null;
    }

    public void markSent(LocalDateTime sentAt) {
        this.deliveryStatus = NotificationDeliveryStatus.SENT;
        this.sentAt = sentAt;
        this.nextRetryAt = null;
        this.lastError = null;
    }

    public void reschedule(LocalDateTime nextRetryAt, String lastError) {
        this.deliveryStatus = NotificationDeliveryStatus.PENDING;
        this.retryCount++;
        this.nextRetryAt = nextRetryAt;
        this.lastError = truncate(lastError);
    }

    public void markFailed(String lastError) {
        this.deliveryStatus = NotificationDeliveryStatus.FAILED;
        this.lastError = truncate(lastError);
    }

    public boolean canRetry() {
        return retryCount < maxRetry;
    }

    /** 재시도 간격은 1분, 5분, 이후 30분이다. */
    private LocalDateTime nextRetryAt(LocalDateTime failedAt) {
        long minutes = switch (retryCount + 1) {
            case 1 -> 1L;
            case 2 -> 5L;
            default -> 30L;
        };
        return failedAt.plusMinutes(minutes);
    }

    private String truncate(String value) {
        if (value == null || value.length() <= 1000) {
            return value;
        }
        return value.substring(0, 1000);
    }
}
