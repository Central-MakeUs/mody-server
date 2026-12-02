package cmc.mody.record.application.dto;

import cmc.mody.record.domain.RecordType;
import java.time.LocalTime;

public record RecordSummaryResult(
    Long recordId,
    RecordType recordType,
    Long memberId,
    String nickname,
    String profileImageUrl,
    LocalTime recordedTime,
    String menu,
    Integer exerciseDurationMinutes,
    String exerciseName,
    String imageUrl,
    String thumbnailImageUrl,
    String displayImageUrl,
    ImageCropRegionResult imageCropRegion,
    int recordingStreakDays
) {
}
