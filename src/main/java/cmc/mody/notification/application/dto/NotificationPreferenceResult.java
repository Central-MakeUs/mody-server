package cmc.mody.notification.application.dto;

import cmc.mody.notification.domain.MealType;
import cmc.mody.notification.domain.NotificationSetting;
import java.util.List;

public record NotificationPreferenceResult(
    boolean recordReminderEnabled,
    boolean commentNotificationEnabled,
    boolean challengeNotificationEnabled,
    List<MealReminderResult> mealSchedules,
    List<ExerciseReminderResult> exerciseSchedules
) {
    public static NotificationPreferenceResult defaults(List<ExerciseReminderResult> exerciseSchedules) {
        return new NotificationPreferenceResult(
            true,
            true,
            true,
            List.of(
                new MealReminderResult(MealType.BREAKFAST, null, true),
                new MealReminderResult(MealType.LUNCH, null, true),
                new MealReminderResult(MealType.DINNER, null, true)
            ),
            exerciseSchedules
        );
    }

    public static NotificationPreferenceResult from(
        NotificationSetting notificationSetting,
        List<ExerciseReminderResult> exerciseSchedules
    ) {
        return new NotificationPreferenceResult(
            notificationSetting.isMealReminderEnabled() || notificationSetting.isExerciseReminderEnabled(),
            notificationSetting.isCommentNotificationEnabled(),
            notificationSetting.isChallengeNotificationEnabled(),
            List.of(
                MealReminderResult.from(MealType.BREAKFAST, notificationSetting.getBreakfastTime()),
                MealReminderResult.from(MealType.LUNCH, notificationSetting.getLunchTime()),
                MealReminderResult.from(MealType.DINNER, notificationSetting.getDinnerTime())
            ),
            exerciseSchedules
        );
    }
}
