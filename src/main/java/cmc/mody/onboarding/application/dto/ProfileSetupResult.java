package cmc.mody.onboarding.application.dto;

public record ProfileSetupResult(
    Long memberId,
    Long weightRecordId,
    boolean personalInfoCompleted
) {
}
