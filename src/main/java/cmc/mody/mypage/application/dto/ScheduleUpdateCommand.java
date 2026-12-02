package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import java.util.List;

public record ScheduleUpdateCommand(
    List<MealScheduleCommand> mealSchedules,
    List<ExerciseScheduleCommand> exerciseSchedules
) {
    public List<NotificationPreferenceService.MealScheduleCommand> toMealPreferenceCommands() {
        return mealSchedules.stream()
            .map(MealScheduleCommand::toPreferenceCommand)
            .toList();
    }

    public List<NotificationPreferenceService.ExerciseScheduleCommand> toExercisePreferenceCommands() {
        return exerciseSchedules.stream()
            .map(ExerciseScheduleCommand::toPreferenceCommand)
            .toList();
    }
}
