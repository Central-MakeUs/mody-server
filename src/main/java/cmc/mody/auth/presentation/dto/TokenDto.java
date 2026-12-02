package cmc.mody.auth.presentation.dto;

public record TokenDto(
    Long id,
    String accessToken,
    String refreshToken,
    boolean personalInfoCompleted,
    boolean mainAccessible,
    boolean groupOnboardingCompleted
) {
    /** 방금 발급한 토큰. 진입 상태는 모두 false이며 로그인 응답에서 {@link #withEntryState}로 채운다. */
    public static TokenDto of(Long id, String accessToken, String refreshToken) {
        return new TokenDto(id, accessToken, refreshToken, false, false, false);
    }

    public TokenDto withEntryState(
        boolean personalInfoCompleted,
        boolean mainAccessible,
        boolean groupOnboardingCompleted
    ) {
        return new TokenDto(
            id,
            accessToken,
            refreshToken,
            personalInfoCompleted,
            mainAccessible,
            groupOnboardingCompleted
        );
    }
}
