package cmc.mody.challenge.application.dto;

import java.time.LocalDate;

public record AdminWeeklyChallengeUpdateCommand(
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn
) {
}
