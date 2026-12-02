package cmc.mody.challenge.application.dto;

public record ChallengeSummaryResult(
    int daysTogether,
    int allMemberRecordedDays,
    boolean hasStartedStreak,
    int monthlyExerciseMinutes,
    int monthlyCompletedChallengeCount
) {
}
