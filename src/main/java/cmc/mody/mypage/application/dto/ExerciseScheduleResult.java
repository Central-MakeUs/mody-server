package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record ExerciseScheduleResult(
    DayOfWeek dayOfWeek,
    LocalTime time
) {
    public static ExerciseScheduleResult from(NotificationPreferenceService.ExerciseScheduleResult result) {
        return new ExerciseScheduleResult(result.dayOfWeek(), result.time());
    }
}
