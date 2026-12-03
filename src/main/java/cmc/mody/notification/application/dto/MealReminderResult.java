package cmc.mody.notification.application.dto;

import cmc.mody.notification.domain.MealType;
import java.time.LocalTime;

public record MealReminderResult(
    MealType mealType,
    LocalTime time,
    boolean skipped
) {
    public static MealReminderResult from(MealType mealType, LocalTime time) {
        return new MealReminderResult(mealType, time, time == null);
    }
}
