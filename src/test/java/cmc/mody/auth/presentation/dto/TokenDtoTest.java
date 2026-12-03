package cmc.mody.auth.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TokenDtoTest {
    @Test
    @DisplayName("발급 직후 토큰은 진입 상태가 모두 false이고, 로그인 결과로 진입 상태만 채운다.")
    void withEntryState() {
        TokenDto issued = TokenDto.of(1L, "access", "refresh");

        assertThat(issued).isEqualTo(new TokenDto(1L, "access", "refresh", false, false, false));
        assertThat(issued.withEntryState(true, false, true))
            .isEqualTo(new TokenDto(1L, "access", "refresh", true, false, true));
    }
}
