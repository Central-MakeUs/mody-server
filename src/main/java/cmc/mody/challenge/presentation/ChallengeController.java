package cmc.mody.challenge.presentation;

import cmc.mody.auth.presentation.support.CurrentMember;
import cmc.mody.challenge.application.ChallengeHomeService;
import cmc.mody.challenge.application.StepChallengeService;
import cmc.mody.challenge.application.WeeklyChallengeService;
import cmc.mody.challenge.application.dto.ChallengeSummaryResult;
import cmc.mody.challenge.application.dto.ImageCropRegionCommand;
import cmc.mody.challenge.application.dto.ImageCropRegionResult;
import cmc.mody.challenge.application.dto.NudgeButtonStatus;
import cmc.mody.challenge.application.dto.NudgeResult;
import cmc.mody.challenge.application.dto.NudgeTargetListResult;
import cmc.mody.challenge.application.dto.NudgeTargetResult;
import cmc.mody.challenge.application.dto.StepChallengeChangeCommand;
import cmc.mody.challenge.application.dto.StepChallengeChangeResult;
import cmc.mody.challenge.application.dto.StepChallengeOptionListResult;
import cmc.mody.challenge.application.dto.StepChallengeOptionResult;
import cmc.mody.challenge.application.dto.StepChallengeStatusResult;
import cmc.mody.challenge.application.dto.StepRankingListResult;
import cmc.mody.challenge.application.dto.StepRankingResult;
import cmc.mody.challenge.application.dto.StepRecordUpsertCommand;
import cmc.mody.challenge.application.dto.StepRecordUpsertResult;
import cmc.mody.challenge.application.dto.WalkedRegionListResult;
import cmc.mody.challenge.application.dto.WalkedRegionResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeDetailResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeListResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeParticipantResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofCreateCommand;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofCreateResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofListResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeShareResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeSummaryResult;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import cmc.mody.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class ChallengeController {
    private final ChallengeHomeService challengeHomeService;
    private final StepChallengeService stepChallengeService;
    private final WeeklyChallengeService weeklyChallengeService;

    @GetMapping("/groups/{groupId}/challenges/summary")
    public ApiResponse<ChallengeSummaryResponse> getChallengeSummary(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        ChallengeSummaryResult result = challengeHomeService.getChallengeSummary(memberId, groupId);
        return ApiResponse.ok(ChallengeSummaryResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/challenges/step/current")
    public ApiResponse<StepChallengeStatusResponse> getCurrentStepChallenge(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        StepChallengeStatusResult result = stepChallengeService.getCurrentStepChallenge(
            memberId,
            groupId
        );
        return ApiResponse.ok(StepChallengeStatusResponse.from(result));
    }

    @PutMapping("/groups/{groupId}/challenges/step/records")
    public ApiResponse<StepRecordUpsertResponse> upsertDailyStepRecord(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @Valid @RequestBody StepRecordUpsertRequest request
    ) {
        StepRecordUpsertResult result = stepChallengeService.upsertDailyStepRecord(
            memberId,
            groupId,
            request.toCommand()
        );
        return ApiResponse.ok(StepRecordUpsertResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/challenges/weekly")
    public ApiResponse<WeeklyChallengeListResponse> getWeeklyChallenges(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        WeeklyChallengeListResult result = weeklyChallengeService.getWeeklyChallenges(
            memberId,
            groupId
        );
        return ApiResponse.ok(WeeklyChallengeListResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/challenges/nudges")
    public ApiResponse<NudgeTargetListResponse> getNudgeTargets(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        NudgeTargetListResult result = challengeHomeService.getNudgeTargets(memberId, groupId);
        return ApiResponse.ok(NudgeTargetListResponse.from(result));
    }

    @PostMapping("/groups/{groupId}/challenges/nudges/{memberId}")
    public ApiResponse<NudgeResponse> nudgeMember(
        @Parameter(hidden = true) @CurrentMember Long currentMemberId,
        @PathVariable Long groupId,
        @PathVariable Long memberId
    ) {
        NudgeResult result = challengeHomeService.nudgeMember(currentMemberId, groupId, memberId);
        return ApiResponse.ok(NudgeResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/challenges/step/regions")
    public ApiResponse<WalkedRegionListResponse> getWalkedRegions(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        WalkedRegionListResult result = stepChallengeService.getWalkedRegions(memberId, groupId);
        return ApiResponse.ok(WalkedRegionListResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/challenges/step/options")
    public ApiResponse<StepChallengeOptionListResponse> getStepChallengeOptions(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        StepChallengeOptionListResult result = stepChallengeService.getStepChallengeOptions(
            memberId,
            groupId
        );
        return ApiResponse.ok(StepChallengeOptionListResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/challenges/step/rankings")
    public ApiResponse<StepRankingListResponse> getStepRankings(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        StepRankingListResult result = stepChallengeService.getStepRankings(memberId, groupId);
        return ApiResponse.ok(StepRankingListResponse.from(result));
    }

    @PatchMapping("/groups/{groupId}/challenges/step/current")
    public ApiResponse<StepChallengeChangeResponse> changeStepChallenge(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @Valid @RequestBody StepChallengeChangeRequest request
    ) {
        StepChallengeChangeResult result = stepChallengeService.changeStepChallenge(
            memberId,
            groupId,
            request.toCommand()
        );
        return ApiResponse.ok(StepChallengeChangeResponse.from(result));
    }

    @GetMapping("/weekly-challenges/{challengeId}")
    public ApiResponse<WeeklyChallengeDetailResponse> getWeeklyChallengeDetail(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long challengeId
    ) {
        WeeklyChallengeDetailResult result = weeklyChallengeService.getWeeklyChallengeDetail(
            memberId,
            challengeId
        );
        return ApiResponse.ok(WeeklyChallengeDetailResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/weekly-challenges/{groupChallengeId}/proofs")
    public ApiResponse<WeeklyChallengeProofListResponse> getWeeklyChallengeProofs(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long groupChallengeId
    ) {
        WeeklyChallengeProofListResult result = weeklyChallengeService.getWeeklyChallengeProofs(
            memberId,
            groupId,
            groupChallengeId
        );
        return ApiResponse.ok(WeeklyChallengeProofListResponse.from(result));
    }

    @PostMapping("/groups/{groupId}/weekly-challenges/{groupChallengeId}/proofs")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WeeklyChallengeProofCreateResponse> createWeeklyChallengeProof(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long groupChallengeId,
        @Valid @RequestBody WeeklyChallengeProofCreateRequest request
    ) {
        WeeklyChallengeProofCreateResult result = weeklyChallengeService.createWeeklyChallengeProof(
            memberId,
            groupId,
            groupChallengeId,
            request.toCommand()
        );
        return ApiResponse.created(WeeklyChallengeProofCreateResponse.from(result));
    }

    @PostMapping("/groups/{groupId}/weekly-challenges/{groupChallengeId}/share")
    public ApiResponse<WeeklyChallengeShareResponse> shareWeeklyChallenge(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId,
        @PathVariable Long groupChallengeId
    ) {
        WeeklyChallengeShareResult result = weeklyChallengeService.shareWeeklyChallenge(
            memberId,
            groupId,
            groupChallengeId
        );
        return ApiResponse.ok(WeeklyChallengeShareResponse.from(result));
    }

    public record ChallengeSummaryResponse(
        int daysTogether,
        int allMemberRecordedDays,
        boolean hasStartedStreak,
        int monthlyExerciseMinutes,
        int monthlyCompletedChallengeCount
    ) {
        public static ChallengeSummaryResponse from(ChallengeSummaryResult result) {
            return new ChallengeSummaryResponse(
                result.daysTogether(),
                result.allMemberRecordedDays(),
                result.hasStartedStreak(),
                result.monthlyExerciseMinutes(),
                result.monthlyCompletedChallengeCount()
            );
        }
    }

    public record StepChallengeStatusResponse(
        Long groupChallengeId,
        String title,
        int targetStepCount,
        int currentStepCount,
        LocalDateTime stepCountFetchFromAt,
        GroupChallengeStatus challengeStatus
    ) {
        public static StepChallengeStatusResponse from(StepChallengeStatusResult result) {
            return new StepChallengeStatusResponse(
                result.groupChallengeId(),
                result.title(),
                result.targetStepCount(),
                result.currentStepCount(),
                result.stepCountFetchFromAt(),
                result.challengeStatus()
            );
        }
    }

    public record StepRecordUpsertRequest(
        @NotNull(message = "기록 날짜는 필수입니다.")
        @PastOrPresent(message = "기록 날짜는 오늘 이전이어야 합니다.")
        LocalDate recordedOn,
        @PositiveOrZero(message = "걸음 수는 0 이상이어야 합니다.")
        int stepCount
    ) {
        public StepRecordUpsertCommand toCommand() {
            return new StepRecordUpsertCommand(recordedOn, stepCount);
        }
    }

    public record StepRecordUpsertResponse(
        Long groupChallengeId,
        LocalDate recordedOn,
        int stepCount,
        int currentStepCount,
        int targetStepCount,
        boolean completed
    ) {
        public static StepRecordUpsertResponse from(StepRecordUpsertResult result) {
            return new StepRecordUpsertResponse(
                result.groupChallengeId(),
                result.recordedOn(),
                result.stepCount(),
                result.currentStepCount(),
                result.targetStepCount(),
                result.completed()
            );
        }
    }

    public record WeeklyChallengeListResponse(List<WeeklyChallengeSummaryResponse> challenges) {
        public static WeeklyChallengeListResponse from(WeeklyChallengeListResult result) {
            return new WeeklyChallengeListResponse(result.challenges().stream()
                .map(WeeklyChallengeSummaryResponse::from)
                .toList());
        }
    }

    public record WeeklyChallengeSummaryResponse(
        Long groupChallengeId,
        Long challengeId,
        String title,
        String deadlineDayOfWeek,
        LocalDate startsOn,
        LocalDate endsOn,
        int remainingDays,
        boolean isComplete,
        int participantCount,
        String randomParticipantNickname,
        List<WeeklyChallengeParticipantResponse> participants
    ) {
        public static WeeklyChallengeSummaryResponse from(WeeklyChallengeSummaryResult result) {
            return new WeeklyChallengeSummaryResponse(
                result.groupChallengeId(),
                result.challengeId(),
                result.title(),
                result.deadlineDayOfWeek(),
                result.startsOn(),
                result.endsOn(),
                result.remainingDays(),
                result.isComplete(),
                result.participantCount(),
                result.randomParticipantNickname(),
                result.participants().stream().map(WeeklyChallengeParticipantResponse::from).toList()
            );
        }
    }

    public record WeeklyChallengeParticipantResponse(Long memberId, String nickname, String profileImageUrl) {
        public static WeeklyChallengeParticipantResponse from(WeeklyChallengeParticipantResult result) {
            return new WeeklyChallengeParticipantResponse(
                result.memberId(),
                result.nickname(),
                result.profileImageUrl()
            );
        }
    }

    public record NudgeTargetListResponse(List<NudgeTargetResponse> members) {
        public static NudgeTargetListResponse from(NudgeTargetListResult result) {
            return new NudgeTargetListResponse(result.members().stream()
                .map(NudgeTargetResponse::from)
                .toList());
        }
    }

    public record NudgeTargetResponse(
        Long memberId,
        String nickname,
        String profileImageUrl,
        boolean recordedToday,
        boolean nudgedToday,
        NudgeButtonStatus buttonStatus
    ) {
        public static NudgeTargetResponse from(NudgeTargetResult result) {
            return new NudgeTargetResponse(
                result.memberId(),
                result.nickname(),
                result.profileImageUrl(),
                result.recordedToday(),
                result.nudgedToday(),
                result.buttonStatus()
            );
        }
    }

    public record NudgeResponse(boolean nudgedToday, NudgeButtonStatus buttonStatus) {
        public static NudgeResponse from(NudgeResult result) {
            return new NudgeResponse(result.nudgedToday(), result.buttonStatus());
        }
    }

    public record WalkedRegionListResponse(List<WalkedRegionResponse> regions) {
        public static WalkedRegionListResponse from(WalkedRegionListResult result) {
            return new WalkedRegionListResponse(result.regions().stream()
                .map(WalkedRegionResponse::from)
                .toList());
        }
    }

    public record WalkedRegionResponse(String regionName, String regionImageUrl) {
        public static WalkedRegionResponse from(WalkedRegionResult result) {
            return new WalkedRegionResponse(result.regionName(), result.regionImageUrl());
        }
    }

    public record StepChallengeOptionListResponse(List<StepChallengeOptionResponse> options) {
        public static StepChallengeOptionListResponse from(StepChallengeOptionListResult result) {
            return new StepChallengeOptionListResponse(result.options().stream()
                .map(StepChallengeOptionResponse::from)
                .toList());
        }
    }

    public record StepChallengeOptionResponse(
        Long challengeId,
        String title,
        String departure,
        String destination,
        double distanceKm,
        int targetStepCount,
        boolean selected,
        boolean completed
    ) {
        public static StepChallengeOptionResponse from(StepChallengeOptionResult result) {
            return new StepChallengeOptionResponse(
                result.challengeId(),
                result.title(),
                result.departure(),
                result.destination(),
                result.distanceKm(),
                result.targetStepCount(),
                result.selected(),
                result.completed()
            );
        }
    }

    public record StepRankingListResponse(List<StepRankingResponse> rankings) {
        public static StepRankingListResponse from(StepRankingListResult result) {
            return new StepRankingListResponse(result.rankings().stream()
                .map(StepRankingResponse::from)
                .toList());
        }
    }

    public record StepRankingResponse(int rank, Long memberId, String nickname, String profileImageUrl, int stepCount) {
        public static StepRankingResponse from(StepRankingResult result) {
            return new StepRankingResponse(
                result.rank(),
                result.memberId(),
                result.nickname(),
                result.profileImageUrl(),
                result.stepCount()
            );
        }
    }

    public record StepChallengeChangeRequest(
        @NotNull(message = "챌린지 id는 필수입니다.")
        Long challengeId
    ) {
        public StepChallengeChangeCommand toCommand() {
            return new StepChallengeChangeCommand(challengeId);
        }
    }

    public record StepChallengeChangeResponse(
        Long groupChallengeId,
        Long challengeId,
        String title,
        int targetStepCount,
        int currentStepCount,
        LocalDateTime stepCountFetchFromAt
    ) {
        public static StepChallengeChangeResponse from(StepChallengeChangeResult result) {
            return new StepChallengeChangeResponse(
                result.groupChallengeId(),
                result.challengeId(),
                result.title(),
                result.targetStepCount(),
                result.currentStepCount(),
                result.stepCountFetchFromAt()
            );
        }
    }

    public record WeeklyChallengeDetailResponse(Long challengeId, String title, String description, int remainingDays) {
        public static WeeklyChallengeDetailResponse from(WeeklyChallengeDetailResult result) {
            return new WeeklyChallengeDetailResponse(
                result.challengeId(),
                result.title(),
                result.description(),
                result.remainingDays()
            );
        }
    }

    public record WeeklyChallengeProofListResponse(List<WeeklyChallengeProofResponse> proofs) {
        public static WeeklyChallengeProofListResponse from(WeeklyChallengeProofListResult result) {
            return new WeeklyChallengeProofListResponse(result.proofs().stream()
                .map(WeeklyChallengeProofResponse::from)
                .toList());
        }
    }

    public record WeeklyChallengeProofResponse(
        Long proofId,
        String imageUrl,
        ImageCropRegionResponse imageCropRegion,
        Long memberId,
        String nickname,
        String profileImageUrl
    ) {
        public static WeeklyChallengeProofResponse from(WeeklyChallengeProofResult result) {
            return new WeeklyChallengeProofResponse(
                result.proofId(),
                result.imageUrl(),
                ImageCropRegionResponse.from(result.imageCropRegion()),
                result.memberId(),
                result.nickname(),
                result.profileImageUrl()
            );
        }
    }

    public record WeeklyChallengeProofCreateRequest(
        @NotBlank(message = "이미지 key는 필수입니다.")
        String imageKey,
        @Valid
        ImageCropRegionRequest imageCropRegion
    ) {
        public WeeklyChallengeProofCreateCommand toCommand() {
            return new WeeklyChallengeProofCreateCommand(
                imageKey,
                imageCropRegion == null ? null : imageCropRegion.toCommand()
            );
        }
    }

    public record WeeklyChallengeProofCreateResponse(
        Long proofId,
        Long groupChallengeId,
        String imageUrl,
        ImageCropRegionResponse imageCropRegion
    ) {
        public static WeeklyChallengeProofCreateResponse from(
            WeeklyChallengeProofCreateResult result
        ) {
            return new WeeklyChallengeProofCreateResponse(
                result.proofId(),
                result.groupChallengeId(),
                result.imageUrl(),
                ImageCropRegionResponse.from(result.imageCropRegion())
            );
        }
    }

    public record WeeklyChallengeShareResponse(
        String imageUrl,
        ImageCropRegionResponse imageCropRegion,
        int rows,
        int columns
    ) {
        public static WeeklyChallengeShareResponse from(WeeklyChallengeShareResult result) {
            return new WeeklyChallengeShareResponse(
                result.imageUrl(),
                ImageCropRegionResponse.from(result.imageCropRegion()),
                result.rows(),
                result.columns()
            );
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
}
