package cmc.mody.record.application.dto;

import java.time.LocalDate;
import cmc.mody.record.domain.RecordType;
import java.time.LocalTime;

public record RecordDetailResult(
    Long recordId,
    RecordType recordType,
    Long memberId,
    String nickname,
    String profileImageUrl,
    LocalTime recordedTime,
    LocalDate recordedOn,
    String menu,
    Integer exerciseDurationMinutes,
    String exerciseName,
    String imageUrl,
    String thumbnailImageUrl,
    String displayImageUrl,
    ImageCropRegionResult imageCropRegion,
    boolean isMine
) {
}
