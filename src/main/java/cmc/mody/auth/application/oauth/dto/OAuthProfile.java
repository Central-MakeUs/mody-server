package cmc.mody.auth.application.oauth.dto;

import cmc.mody.member.domain.LoginType;

public record OAuthProfile(
    LoginType loginType,
    String providerUserId,
    String email,
    String nickname,
    String profileImageUrl
) {
    /** 회원을 찾을 수 있는 정보(로그인 수단 + 제공자 회원 id)가 있는지. */
    public boolean isIdentifiable() {
        return loginType != null && providerUserId != null && !providerUserId.isBlank();
    }
}
