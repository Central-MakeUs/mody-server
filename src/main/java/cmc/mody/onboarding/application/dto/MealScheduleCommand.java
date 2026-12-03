package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.dto.MealReminderCommand;
import cmc.mody.notification.domain.MealType;
import java.time.LocalTime;

public record MealScheduleCommand(
    MealType mealType,
    LocalTime time,
    boolean skipped
) {
    public MealReminderCommand toPreferenceCommand() {
        return new MealReminderCommand(mealType, time, skipped);
    }
}
