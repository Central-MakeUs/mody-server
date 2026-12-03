package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.dto.MealReminderResult;
import cmc.mody.notification.domain.MealType;
import java.time.LocalTime;

public record MealScheduleResult(
    MealType mealType,
    LocalTime time,
    boolean skipped
) {
    public static MealScheduleResult from(MealReminderResult result) {
        return new MealScheduleResult(result.mealType(), result.time(), result.skipped());
    }
}
