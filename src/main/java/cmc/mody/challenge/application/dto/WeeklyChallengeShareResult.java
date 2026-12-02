package cmc.mody.challenge.application.dto;

public record WeeklyChallengeShareResult(
    String imageUrl,
    ImageCropRegionResult imageCropRegion,
    int rows,
    int columns
) {
}
