package cmc.mody.mypage.application.dto;

import cmc.mody.member.domain.WeightRecord;
import java.math.BigDecimal;
import java.time.LocalDate;

public record WeightCreateResult(
    Long weightRecordId,
    LocalDate recordedOn,
    BigDecimal weightKg,
    BigDecimal changeFromPreviousKg
) {
    public static WeightCreateResult from(WeightRecord weightRecord) {
        return new WeightCreateResult(
            weightRecord.getId(),
            weightRecord.getRecordedOn(),
            weightRecord.getWeightKg(),
            weightRecord.getChangeFromPreviousKg()
        );
    }
}
