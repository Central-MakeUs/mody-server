package cmc.mody.challenge.application.dto;

import cmc.mody.challenge.domain.ChallengeProof;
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
        return new ImageCropRegionResult(
            proof.getCropX(),
            proof.getCropY(),
            proof.getCropWidth(),
            proof.getCropHeight()
        );
    }
}
