package cmc.mody.record.application.dto;

import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.ImageCrop;
import cmc.mody.record.domain.RecordType;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record RecordCreateCommand(
    RecordType recordType,
    String imageKey,
    LocalTime mealTime,
    String menu,
    Integer exerciseDurationMinutes,
    String exerciseName,
    ImageCropRegionCommand imageCropRegion
) {
    /** 그룹 공유는 activity_record_group으로 하므로 기록 자체의 groupId는 비워 둔다. */
    public ActivityRecord toEntity(Long id, Long memberId, LocalDateTime uploadedAt) {
        return switch (recordType) {
            case MEAL -> ActivityRecord.meal(id, memberId, null, mealTime, menu, imageKey, imageCrop(), uploadedAt);
            case EXERCISE -> ActivityRecord.exercise(
                id, memberId, null, exerciseDurationMinutes, exerciseName, imageKey, imageCrop(), uploadedAt);
        };
    }

    private ImageCrop imageCrop() {
        return imageCropRegion == null ? null : imageCropRegion.toImageCrop();
    }
}
