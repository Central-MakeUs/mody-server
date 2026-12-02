package cmc.mody.mypage.application;

import cmc.mody.notification.application.dto.ExerciseReminderUpdateResult;
import cmc.mody.notification.application.dto.NotificationPreferenceResult;
import cmc.mody.auth.domain.RefreshToken;
import cmc.mody.auth.infrastructure.repository.RefreshTokenRepository;
import cmc.mody.challenge.domain.ChallengeProof;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.StepRecord;
import cmc.mody.challenge.infrastructure.repository.ChallengeProofRepository;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.StepRecordRepository;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.common.upload.ImageUrlResolver;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.domain.SocialAccount;
import cmc.mody.member.domain.WeightRecord;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.member.infrastructure.repository.SocialAccountRepository;
import cmc.mody.member.infrastructure.repository.WeightRecordRepository;
import cmc.mody.mypage.application.dto.GroupMemberListResult;
import cmc.mody.mypage.application.dto.GroupMemberResult;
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
import cmc.mody.notification.application.NotificationPreferenceService;
import cmc.mody.notification.domain.ExerciseSchedule;
import cmc.mody.notification.domain.Notification;
import cmc.mody.notification.domain.NotificationSetting;
import cmc.mody.notification.infrastructure.repository.ExerciseScheduleRepository;
import cmc.mody.notification.infrastructure.repository.MemberPushTokenRepository;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import cmc.mody.notification.infrastructure.repository.NotificationSettingRepository;
import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.ActivityRecordGroup;
import cmc.mody.record.domain.RecordComment;
import cmc.mody.record.domain.RecordViewHistory;
import cmc.mody.record.infrastructure.repository.ActivityRecordGroupRepository;
import cmc.mody.record.infrastructure.repository.ActivityRecordRepository;
import cmc.mody.record.infrastructure.repository.RecordCommentRepository;
import cmc.mody.record.infrastructure.repository.RecordViewHistoryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MypageService {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final NotificationPreferenceService notificationPreferenceService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ModyGroupRepository modyGroupRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final ExerciseScheduleRepository exerciseScheduleRepository;
    private final NotificationRepository notificationRepository;
    private final MemberPushTokenRepository memberPushTokenRepository;
    private final ActivityRecordRepository activityRecordRepository;
    private final ActivityRecordGroupRepository activityRecordGroupRepository;
    private final RecordCommentRepository recordCommentRepository;
    private final RecordViewHistoryRepository recordViewHistoryRepository;
    private final GroupChallengeRepository groupChallengeRepository;
    private final ChallengeProofRepository challengeProofRepository;
    private final StepRecordRepository stepRecordRepository;
    private final ImageUrlResolver imageUrlResolver;

    @Transactional(readOnly = true)
    public MyInfoResult getMyInfo(Long memberId) {
        Member member = getMember(memberId);
        boolean mainAccessible = member.isPersonalInfoCompleted() && hasJoinedGroup(memberId);
        return MyInfoResult.of(
            member,
            imageUrlResolver.resolve(member.getProfileImageKey()),
            member.daysTogether(LocalDate.now()),
            mainAccessible
        );
    }

    @Transactional(readOnly = true)
    public ProfileResult getProfile(Long memberId) {
        Member member = getMember(memberId);
        SocialAccount socialAccount = getFirstSocialAccount(memberId);
        return ProfileResult.of(socialAccount, member);
    }

    @Transactional
    public ProfileUpdateResult updateProfile(Long memberId, ProfileUpdateCommand command) {
        Member member = getMember(memberId);
        if (command.hasImageChange()) {
            member.changeProfileImage(command.imageKey());
        }
        member.updateProfile(command.nickname(), command.birthDate());
        syncJoinedGroupProfiles(member, command.hasImageChange());
        return ProfileUpdateResult.of(member, imageUrlResolver.resolve(member.getProfileImageKey()));
    }

    @Transactional(readOnly = true)
    public WeightHistoryResult getWeightHistory(Long memberId) {
        Member member = getMember(memberId);
        return new WeightHistoryResult(
            findStartWeightKg(memberId),
            findCurrentWeightKg(memberId),
            member.getTargetWeightKg()
        );
    }

    /** 목표 체중만 바꾼다. 온보딩 체중 설정과 달리 체중 기록은 추가하지 않는다. */
    @Transactional
    public TargetWeightUpdateResult updateTargetWeight(Long memberId, BigDecimal targetWeightKg) {
        Member member = getMember(memberId);
        member.updateTargetWeight(targetWeightKg);
        return new TargetWeightUpdateResult(member.getTargetWeightKg());
    }

    @Transactional
    public WeightCreateResult createWeight(Long memberId, WeightCreateCommand command) {
        getMember(memberId);
        BigDecimal changeFromPreviousKg = calculateChangeFromPrevious(memberId, command);
        WeightRecord weightRecord = weightRecordRepository.save(new WeightRecord(
            idGenerator.nextId(),
            memberId,
            command.recordedOn(),
            command.weightKg(),
            changeFromPreviousKg
        ));
        return WeightCreateResult.from(weightRecord);
    }

    @Transactional
    public void deleteMe(Long memberId) {
        Member member = getMember(memberId);
        deleteRefreshTokens(memberId);
        deleteSocialAccounts(memberId);
        deleteWeightRecords(memberId);
        deleteNotificationData(memberId);
        leaveJoinedGroups(memberId, LocalDateTime.now());
        deleteMemberRecordsAndComments(memberId);
        deleteRecordViewHistories(memberId);
        deleteChallengeData(memberId);
        member.delete();
        log.info("member withdrawn memberId={}", memberId);
    }

    @Transactional(readOnly = true)
    public NotificationSettingResult getNotificationSettings(Long memberId) {
        getMember(memberId);
        return NotificationSettingResult.from(notificationPreferenceService.getPreferences(memberId));
    }

    @Transactional
    public NotificationSettingResult updateNotificationSettings(Long memberId, NotificationSettingCommand command) {
        getMember(memberId);
        return NotificationSettingResult.from(
            notificationPreferenceService.updateReminderFlags(memberId, command.toReminderFlagCommand())
        );
    }

    @Transactional
    public ScheduleUpdateResult updateSchedules(Long memberId, ScheduleUpdateCommand command) {
        getMember(memberId);
        NotificationPreferenceResult mealResult =
            notificationPreferenceService.updateMealTimes(memberId, command.toMealPreferenceCommands());
        ExerciseReminderUpdateResult exerciseResult =
            notificationPreferenceService.updateExerciseSchedules(memberId, command.toExercisePreferenceCommands());
        return ScheduleUpdateResult.from(mealResult, exerciseResult);
    }

    @Transactional(readOnly = true)
    public GroupMemberListResult getGroupMembers(Long memberId, Long groupId) {
        getMember(memberId);
        validateGroupMembership(memberId, groupId);
        List<GroupMemberResult> members = groupMemberRepository
            .findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(groupId, GroupMemberStatus.JOINED)
            .stream()
            .map(this::toGroupMemberResult)
            .toList();
        return new GroupMemberListResult(members);
    }

    @Transactional
    public void leaveGroup(Long memberId, Long groupId) {
        getMember(memberId);
        GroupMember groupMember = getJoinedGroupMember(memberId, groupId);
        deleteGroupRecordsAndComments(memberId, groupId);
        deleteGroupRecordViewHistories(memberId, groupId);
        deleteGroupChallengeData(memberId, groupId);
        groupMember.leave(LocalDateTime.now());
        log.info("group left groupId={}", groupId);
    }

    private SocialAccount getFirstSocialAccount(Long memberId) {
        return socialAccountRepository
            .findFirstByMemberIdAndDeletedAtIsNullOrderByCreatedAtAsc(memberId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MYPAGE_SOCIAL_ACCOUNT_NOT_FOUND));
    }

    /** 그룹에서 보이는 닉네임과 이미지는 마이페이지 프로필을 따라간다. 이미지는 바꿨을 때만 맞춘다. */
    private void syncJoinedGroupProfiles(Member member, boolean imageChanged) {
        findJoinedGroupMembers(member.getId()).forEach(groupMember -> {
            groupMember.updateDisplayNickname(member.getNickname());
            if (imageChanged) {
                groupMember.updateDisplayProfileImageKey(member.getProfileImageKey());
            }
        });
    }

    private BigDecimal findStartWeightKg(Long memberId) {
        return weightRecordRepository
            .findTopByMemberIdAndDeletedAtIsNullOrderByRecordedOnAscCreatedAtAsc(memberId)
            .map(WeightRecord::getWeightKg)
            .orElse(null);
    }

    private BigDecimal findCurrentWeightKg(Long memberId) {
        return weightRecordRepository
            .findTopByMemberIdAndDeletedAtIsNullOrderByRecordedOnDescCreatedAtDesc(memberId)
            .map(WeightRecord::getWeightKg)
            .orElse(null);
    }

    /** 기록 날짜 당일까지의 가장 최근 기록과 비교한다. 이전 기록이 없으면 0이다. */
    private BigDecimal calculateChangeFromPrevious(Long memberId, WeightCreateCommand command) {
        return weightRecordRepository
            .findLatestOnOrBeforeRecordedOn(memberId, command.recordedOn())
            .map(previous -> previous.changeTo(command.weightKg()))
            .orElse(BigDecimal.ZERO);
    }

    private GroupMemberResult toGroupMemberResult(GroupMember groupMember) {
        return GroupMemberResult.of(groupMember, imageUrlResolver.resolve(groupMember.getDisplayProfileImageKey()));
    }

    private GroupMember getJoinedGroupMember(Long memberId, Long groupId) {
        return groupMemberRepository
            .findByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(memberId, groupId, GroupMemberStatus.JOINED)
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND));
    }

    private List<GroupMember> findJoinedGroupMembers(Long memberId) {
        return groupMemberRepository
            .findByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(memberId, GroupMemberStatus.JOINED);
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private void validateGroupMembership(Long memberId, Long groupId) {
        modyGroupRepository.findById(groupId)
            .filter(ModyGroup::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_NOT_FOUND));
        boolean joined = groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            memberId,
            groupId,
            GroupMemberStatus.JOINED
        );
        if (!joined) {
            throw new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND);
        }
    }

    private void deleteRefreshTokens(Long memberId) {
        refreshTokenRepository.findAllByMemberIdAndDeletedAtIsNullOrderByIdAsc(memberId)
            .forEach(RefreshToken::delete);
    }

    private void deleteSocialAccounts(Long memberId) {
        socialAccountRepository.findAllByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(SocialAccount::delete);
    }

    private void deleteWeightRecords(Long memberId) {
        weightRecordRepository.findByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(WeightRecord::delete);
    }

    private void deleteNotificationData(Long memberId) {
        notificationSettingRepository.findAllByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(NotificationSetting::delete);
        exerciseScheduleRepository.findByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(ExerciseSchedule::delete);
        notificationRepository.findByReceiverMemberIdAndDeletedAtIsNull(memberId)
            .forEach(Notification::delete);
        memberPushTokenRepository.deleteAll(memberPushTokenRepository.findByMemberIdAndDeletedAtIsNull(memberId));
    }

    private void leaveJoinedGroups(Long memberId, LocalDateTime leftAt) {
        findJoinedGroupMembers(memberId).forEach(groupMember -> groupMember.leave(leftAt));
    }

    private void deleteMemberRecordsAndComments(Long memberId) {
        List<ActivityRecord> records = activityRecordRepository.findByMemberIdAndDeletedAtIsNull(memberId);
        deleteCommentsOnRecords(records);
        deleteRecordGroups(records);
        recordCommentRepository.findByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(RecordComment::delete);
        records.forEach(ActivityRecord::delete);
    }

    private void deleteRecordViewHistories(Long memberId) {
        recordViewHistoryRepository.findActiveByMemberId(memberId)
            .forEach(RecordViewHistory::delete);
    }

    private void deleteChallengeData(Long memberId) {
        challengeProofRepository.findByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(ChallengeProof::delete);
        stepRecordRepository.findByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(StepRecord::delete);
    }

    private void deleteGroupRecordsAndComments(Long memberId, Long groupId) {
        List<ActivityRecordGroup> recordGroups =
            activityRecordGroupRepository.findByMemberIdAndGroupIdAndDeletedAtIsNull(memberId, groupId);
        List<Long> recordIds = recordGroups.stream()
            .map(ActivityRecordGroup::getRecordId)
            .toList();
        if (!recordIds.isEmpty()) {
            recordCommentRepository.findByRecordIdInAndGroupIdAndDeletedAtIsNull(recordIds, groupId)
                .forEach(RecordComment::delete);
            recordGroups.forEach(ActivityRecordGroup::delete);
        }
        recordCommentRepository.findActiveCommentsByMemberIdAndGroupId(memberId, groupId)
            .forEach(RecordComment::delete);
    }

    private void deleteGroupRecordViewHistories(Long memberId, Long groupId) {
        recordViewHistoryRepository.findActiveByMemberIdAndGroupId(memberId, groupId)
            .forEach(RecordViewHistory::delete);
    }

    private void deleteGroupChallengeData(Long memberId, Long groupId) {
        List<Long> groupChallengeIds = groupChallengeRepository.findByGroupIdAndDeletedAtIsNull(groupId)
            .stream()
            .map(GroupChallenge::getId)
            .toList();
        if (groupChallengeIds.isEmpty()) {
            return;
        }

        challengeProofRepository.findByMemberIdAndGroupChallengeIdInAndDeletedAtIsNull(memberId, groupChallengeIds)
            .forEach(ChallengeProof::delete);
        stepRecordRepository.findByMemberIdAndGroupChallengeIdInAndDeletedAtIsNull(memberId, groupChallengeIds)
            .forEach(StepRecord::delete);
    }

    private void deleteCommentsOnRecords(List<ActivityRecord> records) {
        List<Long> recordIds = records.stream()
            .map(ActivityRecord::getId)
            .toList();
        if (recordIds.isEmpty()) {
            return;
        }
        recordCommentRepository.findByRecordIdInAndDeletedAtIsNull(recordIds)
            .forEach(RecordComment::delete);
    }

    private void deleteRecordGroups(List<ActivityRecord> records) {
        List<Long> recordIds = records.stream()
            .map(ActivityRecord::getId)
            .toList();
        if (recordIds.isEmpty()) {
            return;
        }
        activityRecordGroupRepository.findByRecordIdInAndDeletedAtIsNull(recordIds)
            .forEach(ActivityRecordGroup::delete);
    }

    private boolean hasJoinedGroup(Long memberId) {
        return groupMemberRepository.countByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
            memberId,
            GroupMemberStatus.JOINED
        ) > 0;
    }
}
