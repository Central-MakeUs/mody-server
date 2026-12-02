package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import cmc.mody.notification.domain.MealType;
import java.time.LocalTime;

public record MealScheduleCommand(
    MealType mealType,
    LocalTime time,
    boolean skipped
) {
    public NotificationPreferenceService.MealScheduleCommand toPreferenceCommand() {
        return new NotificationPreferenceService.MealScheduleCommand(mealType, time, skipped);
    }
}
