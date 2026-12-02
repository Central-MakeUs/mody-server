package cmc.mody.onboarding.application.dto;

import java.math.BigDecimal;

public record WeightSetupCommand(
    BigDecimal currentWeightKg,
    BigDecimal targetWeightKg
) {
}
