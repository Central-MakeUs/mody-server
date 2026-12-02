package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.ChallengeProof;
import java.time.LocalDateTime;

public record WeeklyChallengeProofCreateCommand(String imageKey, ImageCropRegionCommand imageCropRegion) {
    public ChallengeProof toEntity(Long id, Long groupChallengeId, Long memberId, LocalDateTime uploadedAt) {
        if (imageCropRegion == null) {
            return new ChallengeProof(id, groupChallengeId, memberId, imageKey, uploadedAt);
        }
        return new ChallengeProof(
            id,
            groupChallengeId,
            memberId,
            imageKey,
            imageCropRegion.x(),
            imageCropRegion.y(),
            imageCropRegion.width(),
            imageCropRegion.height(),
            uploadedAt
        );
    }
}
