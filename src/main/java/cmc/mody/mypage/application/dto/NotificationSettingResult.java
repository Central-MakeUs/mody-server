package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import java.util.List;

public record NotificationSettingResult(
    boolean recordReminderEnabled,
    boolean commentNotificationEnabled,
    boolean challengeNotificationEnabled,
    List<MealScheduleResult> mealSchedules,
    List<ExerciseScheduleResult> exerciseSchedules
) {
    public static NotificationSettingResult from(
        NotificationPreferenceService.NotificationPreferenceResult result
    ) {
        return new NotificationSettingResult(
            result.recordReminderEnabled(),
            result.commentNotificationEnabled(),
            result.challengeNotificationEnabled(),
            result.mealSchedules().stream()
                .map(MealScheduleResult::from)
                .toList(),
            result.exerciseSchedules().stream()
                .map(ExerciseScheduleResult::from)
                .toList()
        );
    }
}
