package cmc.mody.record.application.dto;

import cmc.mody.record.domain.ActivityRecord;
import java.util.List;

public record RecordCreateResult(Long recordId, List<Long> groupIds) {
    public static RecordCreateResult of(ActivityRecord record, List<Long> groupIds) {
        return new RecordCreateResult(record.getId(), groupIds);
    }
}
