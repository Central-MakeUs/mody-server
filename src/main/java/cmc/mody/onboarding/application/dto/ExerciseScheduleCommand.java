package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.dto.ExerciseReminderCommand;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record ExerciseScheduleCommand(
    DayOfWeek dayOfWeek,
    LocalTime time
) {
    public ExerciseReminderCommand toPreferenceCommand() {
        return new ExerciseReminderCommand(dayOfWeek, time);
    }
}
