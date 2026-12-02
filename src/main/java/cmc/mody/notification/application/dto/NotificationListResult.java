package cmc.mody.notification.application.dto;

import java.util.List;

public record NotificationListResult(List<NotificationResult> notifications, Long nextCursor, boolean hasNext) {
}
