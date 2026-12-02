package cmc.mody.challenge.application.dto;

import java.time.LocalDate;

public record StepRecordUpsertResult(
    Long groupChallengeId,
    LocalDate recordedOn,
    int stepCount,
    int currentStepCount,
    int targetStepCount,
    boolean completed
) {
}
