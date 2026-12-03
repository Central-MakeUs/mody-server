package cmc.mody.challenge.application.dto;

import java.time.LocalDate;

public record AdminWeeklyChallengeCreateResult(
    Long groupChallengeId,
    Long challengeId,
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn
) {
}
