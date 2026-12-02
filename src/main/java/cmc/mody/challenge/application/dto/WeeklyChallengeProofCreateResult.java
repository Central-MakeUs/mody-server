package cmc.mody.challenge.application.dto;

public record WeeklyChallengeProofCreateResult(
    Long proofId,
    Long groupChallengeId,
    String imageUrl,
    ImageCropRegionResult imageCropRegion
) {
}
