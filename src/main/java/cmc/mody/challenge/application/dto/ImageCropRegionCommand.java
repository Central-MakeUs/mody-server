package cmc.mody.challenge.application.dto;

import java.math.BigDecimal;

public record ImageCropRegionCommand(
    BigDecimal x,
    BigDecimal y,
    BigDecimal width,
    BigDecimal height
) {
}
