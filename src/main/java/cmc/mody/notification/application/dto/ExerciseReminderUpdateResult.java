package cmc.mody.notification.application.dto;

import java.util.List;

public record ExerciseReminderUpdateResult(
    List<ExerciseReminderResult> schedules
) {
}
