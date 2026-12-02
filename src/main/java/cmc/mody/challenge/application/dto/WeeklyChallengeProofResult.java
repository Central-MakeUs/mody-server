package cmc.mody.challenge.application.dto;

public record WeeklyChallengeProofResult(
    Long proofId,
    String imageUrl,
    ImageCropRegionResult imageCropRegion,
    Long memberId,
    String nickname,
    String profileImageUrl
) {
}
