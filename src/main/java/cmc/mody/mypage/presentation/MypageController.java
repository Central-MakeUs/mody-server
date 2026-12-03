package cmc.mody.mypage.presentation;

import cmc.mody.auth.presentation.support.CurrentMember;
import cmc.mody.common.api.ApiResponse;
import cmc.mody.mypage.application.MypageService;
import cmc.mody.mypage.application.dto.ExerciseScheduleCommand;
import cmc.mody.mypage.application.dto.ExerciseScheduleResult;
import cmc.mody.mypage.application.dto.GroupMemberListResult;
import cmc.mody.mypage.application.dto.GroupMemberResult;
import cmc.mody.mypage.application.dto.MealScheduleCommand;
import cmc.mody.mypage.application.dto.MealScheduleResult;
import cmc.mody.mypage.application.dto.MyInfoResult;
import cmc.mody.mypage.application.dto.NotificationSettingCommand;
import cmc.mody.mypage.application.dto.NotificationSettingResult;
import cmc.mody.mypage.application.dto.ProfileResult;
import cmc.mody.mypage.application.dto.ProfileUpdateCommand;
import cmc.mody.mypage.application.dto.ProfileUpdateResult;
import cmc.mody.mypage.application.dto.ScheduleUpdateCommand;
import cmc.mody.mypage.application.dto.ScheduleUpdateResult;
import cmc.mody.mypage.application.dto.TargetWeightUpdateResult;
import cmc.mody.mypage.application.dto.WeightCreateCommand;
import cmc.mody.mypage.application.dto.WeightCreateResult;
import cmc.mody.mypage.application.dto.WeightHistoryResult;
import cmc.mody.notification.domain.MealType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/v1/mypage")
public class MypageController {
    private final MypageService mypageService;

    @GetMapping("/weights")
    public ApiResponse<WeightHistoryResponse> getWeightHistory(
        @Parameter(hidden = true) @CurrentMember Long memberId
    ) {
        WeightHistoryResult result = mypageService.getWeightHistory(memberId);
        return ApiResponse.ok(WeightHistoryResponse.from(result));
    }

    @PostMapping("/weights")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WeightCreateResponse> createWeight(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @Valid @RequestBody WeightCreateRequest request
    ) {
        WeightCreateResult result = mypageService.createWeight(memberId, request.toCommand());
        return ApiResponse.created(WeightCreateResponse.from(result));
    }

    @PatchMapping("/target-weight")
    public ApiResponse<TargetWeightUpdateResponse> updateTargetWeight(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @Valid @RequestBody TargetWeightUpdateRequest request
    ) {
        TargetWeightUpdateResult result = mypageService.updateTargetWeight(
            memberId,
            request.targetWeightKg()
        );
        return ApiResponse.ok(new TargetWeightUpdateResponse(result.targetWeightKg()));
    }

    @GetMapping("/me")
    public ApiResponse<MyInfoResponse> getMyInfo(@Parameter(hidden = true) @CurrentMember Long memberId) {
        MyInfoResult result = mypageService.getMyInfo(memberId);
        return ApiResponse.ok(MyInfoResponse.from(result));
    }

    @DeleteMapping("/me")
    public ApiResponse<Void> deleteMe(@Parameter(hidden = true) @CurrentMember Long memberId) {
        mypageService.deleteMe(memberId);
        return ApiResponse.ok();
    }

    @GetMapping("/profile")
    public ApiResponse<ProfileResponse> getProfile(@Parameter(hidden = true) @CurrentMember Long memberId) {
        ProfileResult result = mypageService.getProfile(memberId);
        return ApiResponse.ok(ProfileResponse.from(result));
    }

    @PatchMapping("/profile")
    public ApiResponse<ProfileUpdateResponse> updateProfile(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @Valid @RequestBody ProfileUpdateRequest request
    ) {
        ProfileUpdateResult result = mypageService.updateProfile(memberId, request.toCommand());
        return ApiResponse.ok(ProfileUpdateResponse.from(result));
    }

    @GetMapping("/notification-settings")
    public ApiResponse<NotificationSettingResponse> getNotificationSettings(
        @Parameter(hidden = true) @CurrentMember Long memberId
    ) {
        NotificationSettingResult result = mypageService.getNotificationSettings(memberId);
        return ApiResponse.ok(NotificationSettingResponse.from(result));
    }

    @PatchMapping("/notification-settings")
    public ApiResponse<NotificationSettingResponse> updateNotificationSettings(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @Valid @RequestBody NotificationSettingRequest request
    ) {
        NotificationSettingResult result = mypageService.updateNotificationSettings(
            memberId,
            request.toCommand()
        );
        return ApiResponse.ok(NotificationSettingResponse.from(result));
    }

    @PutMapping("/schedules")
    public ApiResponse<ScheduleResponse> updateSchedules(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @Valid @RequestBody ScheduleRequest request
    ) {
        ScheduleUpdateResult result = mypageService.updateSchedules(
            memberId,
            request.toCommand()
        );
        return ApiResponse.ok(ScheduleResponse.from(result));
    }

    @GetMapping("/groups/{groupId}/members")
    public ApiResponse<GroupMemberListResponse> getGroupMembers(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        GroupMemberListResult result = mypageService.getGroupMembers(memberId, groupId);
        return ApiResponse.ok(GroupMemberListResponse.from(result));
    }

    @DeleteMapping("/groups/{groupId}/members/me")
    public ApiResponse<Void> leaveGroup(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long groupId
    ) {
        mypageService.leaveGroup(memberId, groupId);
        return ApiResponse.ok();
    }

    public record WeightHistoryResponse(
        BigDecimal startWeightKg,
        BigDecimal currentWeightKg,
        BigDecimal targetWeightKg
    ) {
        public static WeightHistoryResponse from(WeightHistoryResult result) {
            return new WeightHistoryResponse(
                result.startWeightKg(),
                result.currentWeightKg(),
                result.targetWeightKg()
            );
        }
    }

    public record WeightCreateRequest(
        @NotNull(message = "체중 기록일은 필수입니다.")
        @PastOrPresent(message = "체중 기록일은 오늘 또는 과거 날짜여야 합니다.")
        LocalDate recordedOn,
        @NotNull(message = "체중은 필수입니다.")
        @DecimalMin(value = "20.0", message = "체중은 20kg 이상이어야 합니다.")
        @DecimalMax(value = "300.0", message = "체중은 300kg 이하여야 합니다.")
        @Digits(integer = 3, fraction = 2, message = "체중은 소수점 둘째 자리까지 입력해주세요.")
        BigDecimal weightKg
    ) {
        public WeightCreateCommand toCommand() {
            return new WeightCreateCommand(recordedOn, weightKg);
        }
    }

    public record TargetWeightUpdateRequest(
        @NotNull(message = "목표 체중은 필수입니다.")
        @DecimalMin(value = "20.0", message = "목표 체중은 20kg 이상이어야 합니다.")
        @DecimalMax(value = "300.0", message = "목표 체중은 300kg 이하여야 합니다.")
        @Digits(integer = 3, fraction = 2, message = "목표 체중은 소수점 둘째 자리까지 입력해주세요.")
        BigDecimal targetWeightKg
    ) {
    }

    public record TargetWeightUpdateResponse(BigDecimal targetWeightKg) {
    }

    public record WeightCreateResponse(
        Long weightRecordId,
        LocalDate recordedOn,
        BigDecimal weightKg,
        BigDecimal changeFromPreviousKg
    ) {
        public static WeightCreateResponse from(WeightCreateResult result) {
            return new WeightCreateResponse(
                result.weightRecordId(),
                result.recordedOn(),
                result.weightKg(),
                result.changeFromPreviousKg()
            );
        }
    }

    public record MyInfoResponse(
        Long memberId,
        String nickname,
        String profileImageUrl,
        int daysTogether,
        boolean personalInfoCompleted,
        boolean groupOnboardingCompleted,
        boolean mainAccessible
    ) {
        public static MyInfoResponse from(MyInfoResult result) {
            return new MyInfoResponse(
                result.memberId(),
                result.nickname(),
                result.profileImageUrl(),
                result.daysTogether(),
                result.personalInfoCompleted(),
                result.groupOnboardingCompleted(),
                result.mainAccessible()
            );
        }
    }

    public record ProfileResponse(String loginType, String name, LocalDate birthDate) {
        public static ProfileResponse from(ProfileResult result) {
            return new ProfileResponse(result.loginType(), result.name(), result.birthDate());
        }
    }

    public record ProfileUpdateRequest(
        @NotBlank(message = "닉네임은 필수입니다.")
        @Size(max = 14, message = "닉네임은 14자 이하로 입력해주세요.")
        String nickname,
        @NotNull(message = "생년월일은 필수입니다.")
        @Past(message = "생년월일은 과거 날짜여야 합니다.")
        LocalDate birthDate,
        String imageKey
    ) {
        public ProfileUpdateCommand toCommand() {
            return new ProfileUpdateCommand(nickname, birthDate, imageKey);
        }
    }

    public record ProfileUpdateResponse(String nickname, LocalDate birthDate, String profileImageUrl) {
        public static ProfileUpdateResponse from(ProfileUpdateResult result) {
            return new ProfileUpdateResponse(result.nickname(), result.birthDate(), result.profileImageUrl());
        }
    }

    public record NotificationSettingResponse(
        boolean recordReminderEnabled,
        boolean commentNotificationEnabled,
        boolean challengeNotificationEnabled,
        List<MealScheduleItem> mealSchedules,
        List<ExerciseScheduleItem> exerciseSchedules
    ) {
        public static NotificationSettingResponse from(NotificationSettingResult result) {
            return new NotificationSettingResponse(
                result.recordReminderEnabled(),
                result.commentNotificationEnabled(),
                result.challengeNotificationEnabled(),
                result.mealSchedules().stream()
                    .map(MealScheduleItem::from)
                    .toList(),
                result.exerciseSchedules().stream()
                    .map(ExerciseScheduleItem::from)
                    .toList()
            );
        }
    }

    public record NotificationSettingRequest(
        boolean recordReminderEnabled,
        boolean commentNotificationEnabled,
        boolean challengeNotificationEnabled
    ) {
        public NotificationSettingCommand toCommand() {
            return new NotificationSettingCommand(
                recordReminderEnabled,
                commentNotificationEnabled,
                challengeNotificationEnabled
            );
        }
    }

    public record ExerciseScheduleItem(
        @NotNull(message = "운동 요일은 필수입니다.")
        DayOfWeek dayOfWeek,
        @NotNull(message = "운동 시간은 필수입니다.")
        @JsonFormat(pattern = "HH:mm")
        LocalTime time
    ) {
        public ExerciseScheduleItem {
        }

        public ExerciseScheduleCommand toCommand() {
            return new ExerciseScheduleCommand(dayOfWeek, time);
        }

        public static ExerciseScheduleItem from(ExerciseScheduleResult result) {
            return new ExerciseScheduleItem(result.dayOfWeek(), result.time());
        }
    }

    public record MealScheduleItem(
        @NotNull(message = "식사 타입은 필수입니다.")
        MealType mealType,
        @JsonFormat(pattern = "HH:mm")
        LocalTime time,
        boolean skipped
    ) {
        @JsonIgnore
        @AssertTrue(
            message = "먹지 않음이면 시간은 비워두고, 먹는 식사는 시간을 입력해주세요."
        )
        public boolean isTimeValid() {
            return skipped ? time == null : time != null;
        }

        public MealScheduleCommand toCommand() {
            return new MealScheduleCommand(mealType, time, skipped);
        }

        public static MealScheduleItem from(MealScheduleResult result) {
            return new MealScheduleItem(result.mealType(), result.time(), result.skipped());
        }
    }

    public record ScheduleRequest(
        @NotNull(message = "식사 설정은 필수입니다.")
        @Size(min = 3, max = 3, message = "식사 설정은 아침, 점심, 저녁 3개를 입력해주세요.")
        List<@Valid MealScheduleItem> mealSchedules,
        @NotNull(message = "운동 일정은 필수입니다.")
        List<@Valid ExerciseScheduleItem> exerciseSchedules
    ) {
        @JsonIgnore
        @AssertTrue(message = "식사 설정은 아침, 점심, 저녁을 각각 1개씩 입력해주세요.")
        public boolean isMealTypesValid() {
            if (mealSchedules == null) {
                return true;
            }
            Set<MealType> mealTypes = mealSchedules.stream()
                .map(MealScheduleItem::mealType)
                .filter(Objects::nonNull)
                .collect(() -> EnumSet.noneOf(MealType.class), Set::add, Set::addAll);
            return mealTypes.equals(EnumSet.allOf(MealType.class));
        }

        public ScheduleUpdateCommand toCommand() {
            return new ScheduleUpdateCommand(
                mealSchedules.stream()
                    .map(MealScheduleItem::toCommand)
                    .toList(),
                exerciseSchedules.stream()
                    .map(ExerciseScheduleItem::toCommand)
                    .toList()
            );
        }
    }

    public record ScheduleResponse(
        List<MealScheduleItem> mealSchedules,
        List<ExerciseScheduleItem> exerciseSchedules
    ) {
        public static ScheduleResponse from(ScheduleUpdateResult result) {
            return new ScheduleResponse(
                result.mealSchedules().stream()
                    .map(MealScheduleItem::from)
                    .toList(),
                result.exerciseSchedules().stream()
                    .map(ExerciseScheduleItem::from)
                    .toList()
            );
        }
    }

    public record GroupMemberListResponse(List<GroupMemberResponse> members) {
        public static GroupMemberListResponse from(GroupMemberListResult result) {
            return new GroupMemberListResponse(result.members().stream()
                .map(GroupMemberResponse::from)
                .toList());
        }
    }

    public record GroupMemberResponse(Long memberId, String nickname, String profileImageUrl) {
        public static GroupMemberResponse from(GroupMemberResult result) {
            return new GroupMemberResponse(result.memberId(), result.nickname(), result.profileImageUrl());
        }
    }
}
