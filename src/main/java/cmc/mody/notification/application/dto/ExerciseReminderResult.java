package cmc.mody.notification.application.dto;

import cmc.mody.notification.domain.ExerciseSchedule;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record ExerciseReminderResult(
    DayOfWeek dayOfWeek,
    LocalTime time
) {
    public static ExerciseReminderResult from(ExerciseSchedule exerciseSchedule) {
        return new ExerciseReminderResult(
            exerciseSchedule.getDayOfWeek(),
            exerciseSchedule.getScheduledTime()
        );
    }
}
