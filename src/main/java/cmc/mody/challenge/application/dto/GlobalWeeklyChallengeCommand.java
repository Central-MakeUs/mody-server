package cmc.mody.challenge.application.dto;

import java.time.LocalDate;

public record GlobalWeeklyChallengeCommand(
    String title,
    String description,
    LocalDate startsOn,
    LocalDate endsOn
) {
}
