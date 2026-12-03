package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.ChallengeProof;
import cmc.mody.common.domain.ImageCrop;
import java.math.BigDecimal;

public record ImageCropRegionResult(
    BigDecimal x,
    BigDecimal y,
    BigDecimal width,
    BigDecimal height
) {
    public static ImageCropRegionResult from(ChallengeProof proof) {
        if (!proof.hasCropRegion()) {
            return null;
        }
        ImageCrop crop = proof.getImageCrop();
        return new ImageCropRegionResult(crop.getX(), crop.getY(), crop.getWidth(), crop.getHeight());
    }
}
