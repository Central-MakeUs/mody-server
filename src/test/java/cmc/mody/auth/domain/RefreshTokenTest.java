package cmc.mody.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RefreshTokenTest {
    private final RefreshToken token = new RefreshToken(1L, 10L, "refresh-token");

    @Test
    @DisplayName("토큰을 발급받은 회원만 소유자다.")
    void isOwnedBy() {
        assertThat(token.isOwnedBy(10L)).isTrue();
        assertThat(token.isOwnedBy(11L)).isFalse();
    }

    @Test
    @DisplayName("다른 회원의 토큰이면 INVALID_REFRESH_TOKEN으로 거절한다.")
    void validateOwnedBy() {
        assertThatCode(() -> token.validateOwnedBy(10L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> token.validateOwnedBy(11L))
            .isInstanceOfSatisfying(GeneralException.class,
                exception -> assertThat(exception.getStatus()).isEqualTo(ErrorStatus.INVALID_REFRESH_TOKEN));
    }
}
