package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.ChallengeProof;
import cmc.mody.common.domain.ImageCrop;
import java.time.LocalDateTime;

public record WeeklyChallengeProofCreateCommand(String imageKey, ImageCropRegionCommand imageCropRegion) {
    public ChallengeProof toEntity(Long id, Long groupChallengeId, Long memberId, LocalDateTime uploadedAt) {
        return new ChallengeProof(id, groupChallengeId, memberId, imageKey, imageCrop(), uploadedAt);
    }

    private ImageCrop imageCrop() {
        return imageCropRegion == null ? null : imageCropRegion.toImageCrop();
    }
}
