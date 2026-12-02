package cmc.mody.challenge.application.dto;

import java.time.LocalDate;
import java.util.List;

public record WeeklyChallengeSummaryResult(
    Long groupChallengeId,
    Long challengeId,
    String title,
    String deadlineDayOfWeek,
    LocalDate startsOn,
    LocalDate endsOn,
    int remainingDays,
    boolean isComplete,
    int participantCount,
    String randomParticipantNickname,
    List<WeeklyChallengeParticipantResult> participants
) {
}
