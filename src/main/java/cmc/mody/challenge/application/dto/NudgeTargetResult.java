package cmc.mody.challenge.application.dto;

public record NudgeTargetResult(
    Long memberId,
    String nickname,
    String profileImageUrl,
    boolean recordedToday,
    boolean nudgedToday,
    NudgeButtonStatus buttonStatus
) {
}
