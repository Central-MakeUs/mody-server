package cmc.mody.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WeightRecordTest {
    @Test
    @DisplayName("이전 기록 기준으로 새 체중의 변화량을 구한다.")
    void changeTo() {
        WeightRecord previous = new WeightRecord(
            1L, 10L, LocalDate.of(2026, 12, 1), new BigDecimal("72.50"), BigDecimal.ZERO);

        assertThat(previous.changeTo(new BigDecimal("71.80"))).isEqualByComparingTo("-0.70");
        assertThat(previous.changeTo(new BigDecimal("73.00"))).isEqualByComparingTo("0.50");
    }
}
