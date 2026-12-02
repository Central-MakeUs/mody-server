package cmc.mody.notification.application.dto;

import cmc.mody.notification.domain.MealType;
import java.time.LocalTime;

public record MealReminderCommand(
    MealType mealType,
    LocalTime time,
    boolean skipped
) {
}
