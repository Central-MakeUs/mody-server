package cmc.mody.record.domain;

import java.time.LocalDate;
import java.util.List;

/** 기준일부터 하루도 빠지지 않고 기록한 날 수. */
public final class RecordingStreak {
    private RecordingStreak() {
    }

    /**
     * @param recordedDatesDesc 기록한 날짜. 최신순이고 중복이 없어야 한다.
     * @param baseDate 연속 기록을 세기 시작할 날. 이날 기록이 없으면 0이다.
     */
    public static int count(List<LocalDate> recordedDatesDesc, LocalDate baseDate) {
        int streakDays = 0;
        LocalDate expectedDate = baseDate;
        for (LocalDate recordedDate : recordedDatesDesc) {
            if (recordedDate.isAfter(expectedDate)) {
                continue;
            }
            if (!recordedDate.equals(expectedDate)) {
                break;
            }
            streakDays++;
            expectedDate = expectedDate.minusDays(1);
        }
        return streakDays;
    }
}
