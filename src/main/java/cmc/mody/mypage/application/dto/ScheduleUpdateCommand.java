package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.dto.ExerciseReminderCommand;
import cmc.mody.notification.application.dto.MealReminderCommand;
import java.util.List;

public record ScheduleUpdateCommand(
    List<MealScheduleCommand> mealSchedules,
    List<ExerciseScheduleCommand> exerciseSchedules
) {
    public List<MealReminderCommand> toMealPreferenceCommands() {
        return mealSchedules.stream()
            .map(MealScheduleCommand::toPreferenceCommand)
            .toList();
    }

    public List<ExerciseReminderCommand> toExercisePreferenceCommands() {
        return exerciseSchedules.stream()
            .map(ExerciseScheduleCommand::toPreferenceCommand)
            .toList();
    }
}
