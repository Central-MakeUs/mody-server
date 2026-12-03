package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.GlobalWeeklyChallenge;
import java.time.LocalDate;

public record GlobalWeeklyChallengeResult(
    Long globalWeeklyChallengeId,
    Long challengeId,
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn,
    long linkedGroupCount
) {
    public static GlobalWeeklyChallengeResult from(
        GlobalWeeklyChallenge globalWeeklyChallenge,
        Challenge challenge,
        long linkedGroupCount
    ) {
        return new GlobalWeeklyChallengeResult(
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
