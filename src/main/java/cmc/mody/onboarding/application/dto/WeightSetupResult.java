package cmc.mody.onboarding.application.dto;

import cmc.mody.member.domain.WeightRecord;
import java.math.BigDecimal;
import java.time.LocalDate;

public record WeightSetupResult(
    Long weightRecordId,
    LocalDate recordedOn,
    BigDecimal weightKg,
    BigDecimal changeFromPreviousKg
) {
    public static WeightSetupResult from(WeightRecord weightRecord) {
        return new WeightSetupResult(
            weightRecord.getId(),
            weightRecord.getRecordedOn(),
            weightRecord.getWeightKg(),
            weightRecord.getChangeFromPreviousKg()
        );
    }
}
