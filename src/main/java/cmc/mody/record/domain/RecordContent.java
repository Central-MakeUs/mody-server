package cmc.mody.record.domain;

import java.time.LocalTime;

/** 관리자가 고칠 수 있는 기록 내용. 식단 필드와 운동 필드를 함께 담는다. */
public record RecordContent(
    RecordType recordType,
    LocalTime mealTime,
    String menu,
    Integer exerciseDurationMinutes,
    String exerciseName
) {
}
