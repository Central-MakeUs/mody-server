package cmc.mody.record.presentation;

import cmc.mody.auth.presentation.support.CurrentMember;
import cmc.mody.common.api.ApiResponse;
import cmc.mody.record.application.ActivityRecordService;
import cmc.mody.record.application.dto.ActivityCalendarResult;
import cmc.mody.record.application.dto.ActivityDayResult;
import cmc.mody.record.application.dto.CommentCreateCommand;
import cmc.mody.record.application.dto.CommentCreateResult;
import cmc.mody.record.application.dto.CommentCursorResult;
import cmc.mody.record.application.dto.CommentResult;
import cmc.mody.record.application.dto.CursorRequest;
import cmc.mody.record.application.dto.ImageCropRegionCommand;
import cmc.mody.record.application.dto.ImageCropRegionResult;
import cmc.mody.record.application.dto.RecordCreateCommand;
import cmc.mody.record.application.dto.RecordCreateResult;
import cmc.mody.record.application.dto.RecordCursorResult;
import cmc.mody.record.application.dto.RecordDetailPageResult;
import cmc.mody.record.application.dto.RecordDetailResult;
import cmc.mody.record.application.dto.RecordSummaryResult;
import cmc.mody.record.domain.RecordType;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class ActivityRecordController {
    private static final String MEAL_RECORD_PAYLOAD_MESSAGE =
        "식사 기록은 식사 시간과 메뉴를 입력하고 운동 정보는 비워주세요.";
    private static final String EXERCISE_RECORD_PAYLOAD_MESSAGE =
        "운동 기록은 운동 시간과 운동명을 입력하고 식사 정보는 비워주세요.";

    private final ActivityRecordService activityRecordService;

    @GetMapping("/groups/{groupId}/activities/calendar")
    public ApiResponse<ActivityCalendarResponse> getActivityCalendar(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate baseDate
    ) {
        ActivityCalendarResult result = activityRecordService.getActivityCalendar(
            memberId,
            groupId,
            baseDate
        );
        return ApiResponse.ok(ActivityCalendarResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/records")
    public ApiResponse<RecordCursorResponse> getRecords(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) Long cursor,
        @RequestParam(defaultValue = "20") int size
    ) {
        RecordCursorResult result = activityRecordService.getRecords(
            memberId,
            groupId,
            date,
            CursorRequest.of(cursor, size)
        );
        return ApiResponse.ok(RecordCursorResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/records/{recordId}")
    public ApiResponse<RecordDetailResponse> getRecordDetail(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long recordId,
        @RequestParam(required = false) Long cursor,
        @RequestParam(defaultValue = "20") int size
    ) {
        RecordDetailPageResult result = activityRecordService.getRecordDetail(
            memberId,
            groupId,
            recordId,
            CursorRequest.of(cursor, size)
        );
        return ApiResponse.ok(RecordDetailResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/records/{recordId}/comments")
    public ApiResponse<CommentCursorResponse> getRecordComments(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long recordId,
        @RequestParam(required = false) Long cursor,
        @RequestParam(defaultValue = "20") int size
    ) {
        CommentCursorResult result = activityRecordService.getRecordComments(
            memberId,
            groupId,
            recordId,
            CursorRequest.of(cursor, size)
        );
        return ApiResponse.ok(CommentCursorResponse.from(result));
    }

    @PostMapping("/records")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RecordCreateResponse> createRecord(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @Valid @RequestBody RecordCreateRequest request
    ) {
        RecordCreateResult result = activityRecordService.createRecord(
            memberId,
            request.toCommand()
        );
        return ApiResponse.created(RecordCreateResponse.from(result));
    }

    @DeleteMapping("/records/{recordId}")
    public ApiResponse<Void> deleteRecord(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long recordId
    ) {
        activityRecordService.deleteRecord(memberId, recordId);
        return ApiResponse.ok();
    }

    @PostMapping("/groups/{groupId}/records/{recordId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommentCreateResponse> createComment(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long recordId,
        @Valid @RequestBody CommentCreateRequest request
    ) {
        CommentCreateResult result = activityRecordService.createComment(
            memberId,
            groupId,
            recordId,
            request.toCommand()
        );
        return ApiResponse.created(CommentCreateResponse.from(result));
    }

    @DeleteMapping("/groups/{groupId}/records/{recordId}/comments/{commentId}")
    public ApiResponse<Void> deleteComment(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long recordId,
        @PathVariable Long commentId
    ) {
        activityRecordService.deleteComment(memberId, groupId, recordId, commentId);
        return ApiResponse.ok();
    }

    public record ActivityCalendarResponse(
        LocalDate weekStartDate,
        LocalDate weekEndDate,
        List<ActivityDayResponse> days
    ) {
        public static ActivityCalendarResponse from(ActivityCalendarResult result) {
            return new ActivityCalendarResponse(
                result.weekStartDate(),
                result.weekEndDate(),
                result.days().stream()
                    .map(ActivityDayResponse::from)
                    .toList()
            );
        }
    }

    public record ActivityDayResponse(LocalDate date, String dayOfWeek, boolean hasRecord) {
        public static ActivityDayResponse from(ActivityDayResult result) {
            return new ActivityDayResponse(result.date(), result.date().getDayOfWeek().name(), result.hasRecord());
        }
    }

    public record RecordCursorResponse(List<RecordSummaryResponse> records, Long nextCursor, boolean hasNext) {
        public static RecordCursorResponse from(RecordCursorResult result) {
            return new RecordCursorResponse(result.records().stream()
                .map(RecordSummaryResponse::from)
                .toList(), result.nextCursor(), result.hasNext());
        }
    }

    public record RecordSummaryResponse(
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
        ImageCropRegionResponse imageCropRegion,
        int recordingStreakDays
    ) {
        public static RecordSummaryResponse from(RecordSummaryResult result) {
            return new RecordSummaryResponse(
                result.recordId(),
                result.recordType(),
                result.memberId(),
                result.nickname(),
                result.profileImageUrl(),
                result.recordedTime(),
                result.menu(),
                result.exerciseDurationMinutes(),
                result.exerciseName(),
                result.imageUrl(),
                result.thumbnailImageUrl(),
                result.displayImageUrl(),
                ImageCropRegionResponse.from(result.imageCropRegion()),
                result.recordingStreakDays()
            );
        }
    }

    public record RecordDetailResponse(
        int totalCount,
        int currentIndex,
        List<RecordDetailItemResponse> records,
        Long nextCursor,
        boolean hasNext
    ) {
        public static RecordDetailResponse from(RecordDetailPageResult result) {
            return new RecordDetailResponse(
                result.totalCount(),
                result.currentIndex(),
                result.records().stream()
                    .map(RecordDetailItemResponse::from)
                    .toList(),
                result.nextCursor(),
                result.hasNext()
            );
        }
    }

    public record RecordDetailItemResponse(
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
        ImageCropRegionResponse imageCropRegion,
        boolean isMine
    ) {
        public static RecordDetailItemResponse from(RecordDetailResult result) {
            return new RecordDetailItemResponse(
                result.recordId(),
                result.recordType(),
                result.memberId(),
                result.nickname(),
                result.profileImageUrl(),
                result.recordedTime(),
                result.recordedOn(),
                result.menu(),
                result.exerciseDurationMinutes(),
                result.exerciseName(),
                result.imageUrl(),
                result.thumbnailImageUrl(),
                result.displayImageUrl(),
                ImageCropRegionResponse.from(result.imageCropRegion()),
                result.isMine()
            );
        }
    }

    public record CommentCursorResponse(List<CommentResponse> comments, Long nextCursor, boolean hasNext) {
        public static CommentCursorResponse from(CommentCursorResult result) {
            return new CommentCursorResponse(result.comments().stream()
                .map(CommentResponse::from)
                .toList(), result.nextCursor(), result.hasNext());
        }
    }

    public record CommentResponse(
        Long commentId,
        Long memberId,
        String nickname,
        String profileImageUrl,
        String content,
        String emojiId,
        boolean emojiOnly,
        LocalDateTime createdAt,
        boolean isMine
    ) {
        public static CommentResponse from(CommentResult result) {
            return new CommentResponse(
                result.commentId(),
                result.memberId(),
                result.nickname(),
                result.profileImageUrl(),
                result.content(),
                result.emojiId(),
                result.emojiId() != null,
                result.createdAt(),
                result.isMine()
            );
        }
    }

    public record RecordCreateRequest(
        @NotNull(message = "기록 타입은 필수입니다.")
        RecordType recordType,
        @NotBlank(message = "이미지 키는 필수입니다.")
        @Size(max = 500, message = "이미지 키는 500자 이하로 입력해주세요.")
        @Pattern(
            regexp = "^records/[A-Za-z0-9/_-]+\\.(jpg|jpeg|png|webp)$",
            message = "기록 이미지는 records 도메인으로 발급된 이미지 키여야 합니다."
        )
        String imageKey,
        LocalTime mealTime,
        @Size(max = 100, message = "메뉴는 100자 이하로 입력해주세요.")
        String menu,
        @jakarta.validation.constraints.PositiveOrZero(message = "운동 시간은 0시간 이상이어야 합니다.")
        @Max(value = 24, message = "운동 시간은 24시간 이하로 입력해주세요.")
        Integer exerciseDurationHours,
        @jakarta.validation.constraints.PositiveOrZero(message = "운동 분은 0분 이상이어야 합니다.")
        @Max(value = 59, message = "운동 분은 59분 이하로 입력해주세요.")
        Integer exerciseDurationMinutes,
        @Size(max = 30, message = "운동명은 30자 이하로 입력해주세요.")
        String exerciseName,
        @Valid
        ImageCropRegionRequest imageCropRegion
    ) {
        @AssertTrue(message = MEAL_RECORD_PAYLOAD_MESSAGE)
        public boolean isMealRecordPayloadValid() {
            if (recordType != RecordType.MEAL) {
                return true;
            }
            return mealTime != null
                && hasText(menu)
                && exerciseDurationHours == null
                && exerciseDurationMinutes == null
                && !hasText(exerciseName);
        }

        @AssertTrue(message = EXERCISE_RECORD_PAYLOAD_MESSAGE)
        public boolean isExerciseRecordPayloadValid() {
            if (recordType != RecordType.EXERCISE) {
                return true;
            }
            return totalExerciseDurationMinutes() != null
                && totalExerciseDurationMinutes() > 0
                && totalExerciseDurationMinutes() <= 1440
                && hasText(exerciseName)
                && mealTime == null
                && !hasText(menu);
        }

        public RecordCreateCommand toCommand() {
            return new RecordCreateCommand(
                recordType,
                imageKey,
                mealTime,
                menu,
                totalExerciseDurationMinutes(),
                exerciseName,
                imageCropRegion == null ? null : imageCropRegion.toCommand()
            );
        }

        private boolean hasText(String value) {
            return value != null && !value.isBlank();
        }

        private Integer totalExerciseDurationMinutes() {
            if (exerciseDurationHours == null && exerciseDurationMinutes == null) {
                return null;
            }
            int hours = exerciseDurationHours == null ? 0 : exerciseDurationHours;
            int minutes = exerciseDurationMinutes == null ? 0 : exerciseDurationMinutes;
            return hours * 60 + minutes;
        }
    }

    public record ImageCropRegionRequest(
        @NotNull(message = "이미지 관심 영역 x 좌표는 필수입니다.")
        @DecimalMin(value = "0.0", message = "이미지 관심 영역 x 좌표는 0 이상이어야 합니다.")
        @DecimalMax(value = "1.0", message = "이미지 관심 영역 x 좌표는 1 이하여야 합니다.")
        @Digits(integer = 1, fraction = 17, message = "이미지 관심 영역 x 좌표는 정규화 소수로 입력해주세요.")
        BigDecimal x,
        @NotNull(message = "이미지 관심 영역 y 좌표는 필수입니다.")
        @DecimalMin(value = "0.0", message = "이미지 관심 영역 y 좌표는 0 이상이어야 합니다.")
        @DecimalMax(value = "1.0", message = "이미지 관심 영역 y 좌표는 1 이하여야 합니다.")
        @Digits(integer = 1, fraction = 17, message = "이미지 관심 영역 y 좌표는 정규화 소수로 입력해주세요.")
        BigDecimal y,
        @NotNull(message = "이미지 관심 영역 width는 필수입니다.")
        @DecimalMin(value = "0.0", inclusive = false, message = "이미지 관심 영역 width는 0보다 커야 합니다.")
        @DecimalMax(value = "1.0", message = "이미지 관심 영역 width는 1 이하여야 합니다.")
        @Digits(integer = 1, fraction = 17, message = "이미지 관심 영역 width는 정규화 소수로 입력해주세요.")
        BigDecimal width,
        @NotNull(message = "이미지 관심 영역 height는 필수입니다.")
        @DecimalMin(value = "0.0", inclusive = false, message = "이미지 관심 영역 height는 0보다 커야 합니다.")
        @DecimalMax(value = "1.0", message = "이미지 관심 영역 height는 1 이하여야 합니다.")
        @Digits(integer = 1, fraction = 17, message = "이미지 관심 영역 height는 정규화 소수로 입력해주세요.")
        BigDecimal height
    ) {
        // 클라이언트 크롭 화면의 부동소수점 오차로 경계를 살짝 넘는 값은 허용하고 이미지 경계에 맞춰 저장한다.
        private static final BigDecimal REGION_TOLERANCE = new BigDecimal("0.01");

        @AssertTrue(message = "이미지 관심 영역은 원본 이미지의 정규화 좌표 범위를 벗어날 수 없습니다.")
        public boolean isRegionInsideImage() {
            if (x == null || y == null || width == null || height == null) {
                return true;
            }
            return isInsideImage(x, width) && isInsideImage(y, height);
        }

        public ImageCropRegionCommand toCommand() {
            return new ImageCropRegionCommand(x, y, fitInsideImage(x, width), fitInsideImage(y, height));
        }

        private static boolean isInsideImage(BigDecimal start, BigDecimal length) {
            return start.compareTo(BigDecimal.ONE) < 0
                && start.add(length).compareTo(BigDecimal.ONE.add(REGION_TOLERANCE)) <= 0;
        }

        private static BigDecimal fitInsideImage(BigDecimal start, BigDecimal length) {
            return length.min(BigDecimal.ONE.subtract(start));
        }
    }

    public record ImageCropRegionResponse(BigDecimal x, BigDecimal y, BigDecimal width, BigDecimal height) {
        public static ImageCropRegionResponse from(ImageCropRegionResult result) {
            if (result == null) {
                return null;
            }
            return new ImageCropRegionResponse(result.x(), result.y(), result.width(), result.height());
        }
    }

    public record RecordCreateResponse(Long recordId, List<Long> groupIds) {
        public static RecordCreateResponse from(RecordCreateResult result) {
            return new RecordCreateResponse(result.recordId(), result.groupIds());
        }
    }

    public record CommentCreateRequest(
        @NotBlank(message = "댓글 내용을 입력해주세요.")
        @Size(max = 500, message = "댓글은 500자 이하로 입력해주세요.")
        String content
    ) {
        public CommentCreateCommand toCommand() {
            return new CommentCreateCommand(content);
        }
    }

    public record CommentCreateResponse(Long commentId, Long recordId) {
        public static CommentCreateResponse from(CommentCreateResult result) {
            return new CommentCreateResponse(result.commentId(), result.recordId());
        }
    }
}
