package cmc.mody.mypage.application.dto;

import java.math.BigDecimal;

public record WeightHistoryResult(
    BigDecimal startWeightKg,
    BigDecimal currentWeightKg,
    BigDecimal targetWeightKg
) {
}
