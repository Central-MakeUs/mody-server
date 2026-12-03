package cmc.mody.challenge.application.dto;

import java.time.LocalDate;

public record StepRecordUpsertCommand(LocalDate recordedOn, int stepCount) {
}
