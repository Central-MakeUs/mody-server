package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.GlobalWeeklyChallenge;
import java.time.LocalDate;

public record GlobalWeeklyChallengeCreateResult(
    Long globalWeeklyChallengeId,
    Long challengeId,
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn,
    int linkedGroupCount
) {
    public static GlobalWeeklyChallengeCreateResult from(
        GlobalWeeklyChallenge globalWeeklyChallenge,
        Challenge challenge,
        int linkedGroupCount
    ) {
        return new GlobalWeeklyChallengeCreateResult(
            globalWeeklyChallenge.getId(),
            challenge.getId(),
            challenge.getTitle(),
            challenge.getDescription(),
            globalWeeklyChallenge.getStartsOn(),
            globalWeeklyChallenge.getEndsOn(),
            linkedGroupCount
        );
    }
}
