package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import cmc.mody.notification.domain.MealType;
import java.time.LocalTime;

public record MealScheduleResult(
    MealType mealType,
    LocalTime time,
    boolean skipped
) {
    public static MealScheduleResult from(NotificationPreferenceService.MealScheduleResult result) {
        return new MealScheduleResult(result.mealType(), result.time(), result.skipped());
    }
}
