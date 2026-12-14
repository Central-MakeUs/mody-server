package cmc.mody.notification.application.dto;

import java.time.LocalDate;
import cmc.mody.notification.domain.NotificationType;

/** 친구 식단·운동 기록 알림 요청. type은 BUDDY_MEAL_RECORDED 또는 BUDDY_EXERCISE_RECORDED다. */
public record BuddyRecordCreatedNotificationCommand(
    NotificationType type,
    Long groupId,
    Long recordId,
    Long writerMemberId,
    String nickname,
    LocalDate recordDate
) {
}
