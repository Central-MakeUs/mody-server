package cmc.mody.record.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CursorPageTest {
    @Test
    @DisplayName("요청 크기보다 많이 조회되면 다음 페이지가 있고, 마지막 항목 id가 다음 커서다.")
    void hasNext() {
        CursorPage<Long> page = CursorPage.of(List.of(30L, 20L, 10L), 2, Function.identity());

        assertThat(page.items()).containsExactly(30L, 20L);
        assertThat(page.hasNext()).isTrue();
        assertThat(page.nextCursor()).isEqualTo(20L);
    }

    @Test
    @DisplayName("요청 크기 이하로 조회되면 마지막 페이지다.")
    void lastPage() {
        CursorPage<Long> page = CursorPage.of(List.of(30L, 20L), 2, Function.identity());

        assertThat(page.items()).containsExactly(30L, 20L);
        assertThat(page.hasNext()).isFalse();
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    @DisplayName("크기가 0 이하면 기본 20, 50을 넘으면 50으로 맞춘다.")
    void normalizeCursorRequestSize() {
        assertThat(CursorRequest.of(null, 0).size()).isEqualTo(20);
        assertThat(CursorRequest.of(null, -1).size()).isEqualTo(20);
        assertThat(CursorRequest.of(null, 30).size()).isEqualTo(30);
        assertThat(CursorRequest.of(null, 100).size()).isEqualTo(50);
    }
}
