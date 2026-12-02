package cmc.mody.record.application.dto;

import java.time.LocalDate;

public record ActivityDayResult(LocalDate date, boolean hasRecord) {
}
