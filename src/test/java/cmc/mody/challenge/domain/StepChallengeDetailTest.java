package cmc.mody.challenge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StepChallengeDetailTest {
    private final StepChallengeDetail incheon = detail("인천", 150_000, 1);
    private final StepChallengeDetail cheonan = detail("천안", 200_000, 2);

    @Test
    @DisplayName("누적 걸음 수가 목표 이상이면 도착한 것이다.")
    void isReachedBy() {
        assertThat(incheon.isReachedBy(149_999)).isFalse();
        assertThat(incheon.isReachedBy(150_000)).isTrue();
    }

    @Test
    @DisplayName("노출 순서가 뒤인 구간이 다음 구간이다.")
    void comesAfter() {
        assertThat(cheonan.comesAfter(incheon)).isTrue();
        assertThat(incheon.comesAfter(cheonan)).isFalse();
        assertThat(incheon.comesAfter(incheon)).isFalse();
    }

    @Test
    @DisplayName("지역 이미지 키는 도착지 이름으로 만든다.")
    void regionImageKey() {
        assertThat(incheon.regionImageKey()).isEqualTo("regions/인천.png");
    }

    private static StepChallengeDetail detail(String destination, int targetStepCount, int displayOrder) {
        return new StepChallengeDetail(
            (long) displayOrder,
            (long) displayOrder * 10,
            "서울",
            destination,
            BigDecimal.TEN,
            targetStepCount,
            displayOrder
        );
    }
}
