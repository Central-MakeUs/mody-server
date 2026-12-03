package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.dto.ExerciseReminderResult;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record ExerciseScheduleResult(
    DayOfWeek dayOfWeek,
    LocalTime time
) {
    public static ExerciseScheduleResult from(ExerciseReminderResult result) {
        return new ExerciseScheduleResult(result.dayOfWeek(), result.time());
    }
}
