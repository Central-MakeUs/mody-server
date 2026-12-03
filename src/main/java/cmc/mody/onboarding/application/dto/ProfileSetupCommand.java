package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.dto.ExerciseReminderCommand;
import cmc.mody.notification.application.dto.MealReminderCommand;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ProfileSetupCommand(
    String nickname,
    LocalDate birthDate,
    BigDecimal currentWeightKg,
    BigDecimal targetWeightKg,
    List<MealScheduleCommand> mealSchedules,
    List<ExerciseScheduleCommand> exerciseSchedules
) {
    /** 건너뛰지 않고 시간을 정한 끼니가 하나라도 있으면 식사 알림을 켠다. */
    public boolean hasMealReminder() {
        return mealSchedules.stream()
            .anyMatch(schedule -> !schedule.skipped() && schedule.time() != null);
    }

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
