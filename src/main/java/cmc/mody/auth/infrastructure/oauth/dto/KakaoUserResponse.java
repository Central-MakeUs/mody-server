package cmc.mody.auth.infrastructure.oauth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record KakaoUserResponse(
    Long id,
    Properties properties,
    @JsonProperty("kakao_account")
    Account account
) {
    public String email() {
        return account == null ? null : account.email();
    }

    public String nickname() {
        return properties == null ? null : properties.nickname();
    }

    public String profileImageUrl() {
        return properties == null ? null : properties.profileImage();
    }

    public record Properties(
        String nickname,
        @JsonProperty("profile_image")
        String profileImage
    ) {
    }

    public record Account(
        String email
    ) {
    }
}
