package cmc.mody.auth.application.oauth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.member.domain.LoginType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OAuthProfileTest {
    @Test
    @DisplayName("로그인 수단과 제공자 회원 id가 모두 있어야 회원을 찾을 수 있다.")
    void isIdentifiable() {
        assertThat(profile(LoginType.KAKAO, "123").isIdentifiable()).isTrue();
        assertThat(profile(null, "123").isIdentifiable()).isFalse();
        assertThat(profile(LoginType.KAKAO, null).isIdentifiable()).isFalse();
        assertThat(profile(LoginType.KAKAO, " ").isIdentifiable()).isFalse();
    }

    private OAuthProfile profile(LoginType loginType, String providerUserId) {
        return new OAuthProfile(loginType, providerUserId, null, null, null);
    }
}
