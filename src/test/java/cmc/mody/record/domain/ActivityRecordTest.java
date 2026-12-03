package cmc.mody.record.domain;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.common.domain.ImageCrop;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ActivityRecordTest {
    private static final LocalDateTime UPLOADED_AT = LocalDateTime.of(2026, 7, 1, 18, 42, 31, 500);

    @Test
    @DisplayName("작성자인지 회원 id로 확인한다.")
    void isWrittenBy() {
        ActivityRecord record = ActivityRecord.meal(1L, 10L, null, LocalTime.NOON, "샐러드", "records/1.jpg", UPLOADED_AT);

        assertThat(record.isWrittenBy(10L)).isTrue();
        assertThat(record.isWrittenBy(11L)).isFalse();
    }

    @Test
    @DisplayName("식단 기록 시각은 사용자가 고른 식사 시간이다.")
    void mealRecordedTime() {
        ActivityRecord record = ActivityRecord.meal(
            1L, 10L, null, LocalTime.of(8, 15), "토스트", "records/1.jpg", UPLOADED_AT);

        assertThat(record.recordedTime()).isEqualTo(LocalTime.of(8, 15));
    }

    @Test
    @DisplayName("운동 기록 시각은 올린 시각을 분 단위로 자른 값이다.")
    void exerciseRecordedTime() {
        ActivityRecord record = ActivityRecord.exercise(1L, 10L, null, 30, "러닝", "records/1.jpg", UPLOADED_AT);

        assertThat(record.recordedTime()).isEqualTo(LocalTime.of(18, 42));
    }

    @Test
    @DisplayName("기록한 날은 올린 시각의 날짜다.")
    void recordedOn() {
        ActivityRecord record = ActivityRecord.exercise(1L, 10L, null, 30, "러닝", "records/1.jpg", UPLOADED_AT);

        assertThat(record.recordedOn()).isEqualTo(LocalDate.of(2026, 7, 1));
    }

    @Test
    @DisplayName("크롭 정보를 함께 저장한다.")
    void mealWithImageCrop() {
        ImageCrop crop = new ImageCrop(
            new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("0.3"), new BigDecimal("0.4"));

        ActivityRecord record = ActivityRecord.meal(
            1L, 10L, null, LocalTime.NOON, "샐러드", "records/1.jpg", crop, UPLOADED_AT);

        assertThat(record.getImageCrop()).isEqualTo(crop);
        assertThat(record.getRecordType()).isEqualTo(RecordType.MEAL);
    }
}
