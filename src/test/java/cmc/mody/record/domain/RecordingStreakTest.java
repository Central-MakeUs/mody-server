package cmc.mody.record.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RecordingStreakTest {
    private static final LocalDate BASE = LocalDate.of(2026, 7, 10);

    @Test
    @DisplayName("기준일부터 거꾸로 이어진 날만 센다.")
    void countsConsecutiveDays() {
        List<LocalDate> dates = List.of(BASE, BASE.minusDays(1), BASE.minusDays(2), BASE.minusDays(4));

        assertThat(RecordingStreak.count(dates, BASE)).isEqualTo(3);
    }

    @Test
    @DisplayName("기준일에 기록이 없으면 0이다.")
    void zeroWithoutBaseDate() {
        assertThat(RecordingStreak.count(List.of(BASE.minusDays(1)), BASE)).isZero();
    }

    @Test
    @DisplayName("기준일 이후 기록은 건너뛴다.")
    void skipsFutureDates() {
        List<LocalDate> dates = List.of(BASE.plusDays(1), BASE, BASE.minusDays(1));

        assertThat(RecordingStreak.count(dates, BASE)).isEqualTo(2);
    }
}
