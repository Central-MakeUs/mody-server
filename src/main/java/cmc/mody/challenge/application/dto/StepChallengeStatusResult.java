package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.GroupChallengeStatus;
import java.time.LocalDateTime;

public record StepChallengeStatusResult(
    Long groupChallengeId,
    String title,
    int targetStepCount,
    int currentStepCount,
    LocalDateTime stepCountFetchFromAt,
    GroupChallengeStatus challengeStatus
) {
}
