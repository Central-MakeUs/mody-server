package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record ExerciseScheduleCommand(
    DayOfWeek dayOfWeek,
    LocalTime time
) {
    public NotificationPreferenceService.ExerciseScheduleCommand toPreferenceCommand() {
        return new NotificationPreferenceService.ExerciseScheduleCommand(dayOfWeek, time);
    }
}
