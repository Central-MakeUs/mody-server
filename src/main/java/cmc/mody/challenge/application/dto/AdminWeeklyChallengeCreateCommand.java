package cmc.mody.challenge.application.dto;

import java.time.LocalDate;

public record AdminWeeklyChallengeCreateCommand(
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn
) {
}
