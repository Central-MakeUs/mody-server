package cmc.mody.notification.application.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record ExerciseReminderCommand(
    DayOfWeek dayOfWeek,
    LocalTime time
) {
}
