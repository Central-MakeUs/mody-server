package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.dto.ExerciseReminderUpdateResult;
import cmc.mody.notification.application.dto.NotificationPreferenceResult;
import java.util.List;

public record ScheduleUpdateResult(
    List<MealScheduleResult> mealSchedules,
    List<ExerciseScheduleResult> exerciseSchedules
) {
    public static ScheduleUpdateResult from(
        NotificationPreferenceResult mealResult,
        ExerciseReminderUpdateResult exerciseResult
    ) {
        return new ScheduleUpdateResult(
            mealResult.mealSchedules().stream()
                .map(MealScheduleResult::from)
                .toList(),
            exerciseResult.schedules().stream()
                .map(ExerciseScheduleResult::from)
                .toList()
        );
    }
}
