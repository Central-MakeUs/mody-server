package cmc.mody.record.application.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

public record ActivityCalendarResult(LocalDate weekStartDate, LocalDate weekEndDate, List<ActivityDayResult> days) {
    private static final int DAYS_IN_WEEK = 7;

    public static ActivityCalendarResult of(LocalDate weekStartDate, Set<LocalDate> recordedDates) {
        List<ActivityDayResult> days = IntStream.range(0, DAYS_IN_WEEK)
            .mapToObj(weekStartDate::plusDays)
            .map(date -> new ActivityDayResult(date, recordedDates.contains(date)))
            .toList();
        return new ActivityCalendarResult(weekStartDate, weekStartDate.plusDays(DAYS_IN_WEEK - 1), days);
    }
}
