package cmc.mody.record.application.dto;

import java.util.List;

public record RecordDetailPageResult(
    int totalCount,
    int currentIndex,
    List<RecordDetailResult> records,
    Long nextCursor,
    boolean hasNext
) {
}
