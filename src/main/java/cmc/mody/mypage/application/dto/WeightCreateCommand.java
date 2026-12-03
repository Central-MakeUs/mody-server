package cmc.mody.mypage.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WeightCreateCommand(LocalDate recordedOn, BigDecimal weightKg) {
}
