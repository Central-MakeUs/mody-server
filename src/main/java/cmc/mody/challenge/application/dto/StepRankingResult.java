package cmc.mody.challenge.application.dto;

public record StepRankingResult(
    int rank,
    Long memberId,
    String nickname,
    String profileImageUrl,
    int stepCount
) {
}
