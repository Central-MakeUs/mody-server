package cmc.mody.challenge.application.dto;

public record StepChallengeOptionResult(
    Long challengeId,
    String title,
    String departure,
    String destination,
    double distanceKm,
    int targetStepCount,
    boolean selected,
    boolean completed
) {
}
