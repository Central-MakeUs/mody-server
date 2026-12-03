package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import java.time.LocalDate;

public record AdminWeeklyChallengeResult(
    Long groupChallengeId,
    Long challengeId,
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn,
    GroupChallengeStatus status
) {
    public static AdminWeeklyChallengeResult from(GroupChallenge groupChallenge, Challenge challenge) {
        return new AdminWeeklyChallengeResult(
            groupChallenge.getId(),
            challenge.getId(),
            challenge.getTitle(),
            challenge.getDescription(),
            groupChallenge.getStartsOn(),
            groupChallenge.getEndsOn(),
            groupChallenge.getGroupChallengeStatus()
        );
    }
}
