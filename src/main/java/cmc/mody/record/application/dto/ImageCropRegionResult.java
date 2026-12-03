package cmc.mody.record.application.dto;

import cmc.mody.common.domain.ImageCrop;
import java.math.BigDecimal;

public record ImageCropRegionResult(BigDecimal x, BigDecimal y, BigDecimal width, BigDecimal height) {
    /** 크롭 정보가 없거나 일부만 있으면 null이다. */
    public static ImageCropRegionResult from(ImageCrop crop) {
        if (crop == null || !crop.isComplete()) {
            return null;
        }
        return new ImageCropRegionResult(crop.getX(), crop.getY(), crop.getWidth(), crop.getHeight());
    }
}
