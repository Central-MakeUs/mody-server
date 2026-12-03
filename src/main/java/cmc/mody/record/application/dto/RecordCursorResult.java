package cmc.mody.record.application.dto;

import java.util.List;

public record RecordCursorResult(List<RecordSummaryResult> records, Long nextCursor, boolean hasNext) {
    public static RecordCursorResult from(CursorPage<RecordSummaryResult> page) {
        return new RecordCursorResult(page.items(), page.nextCursor(), page.hasNext());
    }
}
