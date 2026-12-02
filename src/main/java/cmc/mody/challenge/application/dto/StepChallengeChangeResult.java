package cmc.mody.challenge.application.dto;

import java.time.LocalDateTime;

public record StepChallengeChangeResult(
    Long groupChallengeId,
    Long challengeId,
    String title,
    int targetStepCount,
    int currentStepCount,
    LocalDateTime stepCountFetchFromAt
) {
}
