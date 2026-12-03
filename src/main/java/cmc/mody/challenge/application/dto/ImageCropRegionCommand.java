package cmc.mody.challenge.application.dto;

import cmc.mody.common.domain.ImageCrop;
import java.math.BigDecimal;

public record ImageCropRegionCommand(
    BigDecimal x,
    BigDecimal y,
    BigDecimal width,
    BigDecimal height
) {
    public ImageCrop toImageCrop() {
        return new ImageCrop(x, y, width, height);
    }
}
