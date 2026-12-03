package cmc.mody.auth.application.oauth.dto;

public record OAuthMemberResult(
    Long memberId,
    boolean personalInfoCompleted,
    boolean mainAccessible,
    boolean groupOnboardingCompleted
) {
    /** 방금 가입한 회원은 온보딩을 하나도 마치지 않았다. */
    public static OAuthMemberResult signedUp(Long memberId) {
        return new OAuthMemberResult(memberId, false, false, false);
    }
}
