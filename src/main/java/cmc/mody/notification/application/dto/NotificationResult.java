package cmc.mody.notification.application.dto;

import cmc.mody.notification.application.NotificationLinkResolver;
import cmc.mody.notification.domain.Notification;
import cmc.mody.notification.domain.NotificationType;
import java.time.LocalDateTime;

public record NotificationResult(
    Long notificationId,
    NotificationType type,
    String title,
    String description,
    String link,
    LocalDateTime createdAt,
    boolean read
) {
    public static NotificationResult from(Notification notification, NotificationLinkResolver linkResolver) {
        return new NotificationResult(
            notification.getId(),
            notification.getNotificationType(),
            notification.getTitle(),
            notification.getContent(),
            linkResolver.resolve(notification),
            notification.getCreatedAt(),
            notification.isRead()
        );
    }
}
