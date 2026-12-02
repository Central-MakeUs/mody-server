package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import java.util.List;

public record ScheduleUpdateResult(
    List<MealScheduleResult> mealSchedules,
    List<ExerciseScheduleResult> exerciseSchedules
) {
    public static ScheduleUpdateResult from(
        NotificationPreferenceService.NotificationPreferenceResult mealResult,
        NotificationPreferenceService.ExerciseScheduleUpdateResult exerciseResult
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
