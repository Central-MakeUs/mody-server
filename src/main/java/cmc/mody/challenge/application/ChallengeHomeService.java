package cmc.mody.challenge.application;

import cmc.mody.challenge.application.dto.ChallengeSummaryResult;
import cmc.mody.challenge.application.dto.NudgeButtonStatus;
import cmc.mody.challenge.application.dto.NudgeResult;
import cmc.mody.challenge.application.dto.NudgeTargetListResult;
import cmc.mody.challenge.application.dto.NudgeTargetResult;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.upload.ImageUrlResolver;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.application.BuddyNudgeDedupeKey;
import cmc.mody.notification.application.NotificationRequestService;
import cmc.mody.notification.application.dto.BuddyNudgeNotificationCommand;
import cmc.mody.notification.domain.NotificationType;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.RecordType;
import cmc.mody.record.infrastructure.repository.ActivityRecordRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChallengeHomeService {
    private final MemberRepository memberRepository;
    private final ModyGroupRepository modyGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ActivityRecordRepository activityRecordRepository;
    private final GroupChallengeRepository groupChallengeRepository;
    private final NotificationRequestService notificationRequestService;
    private final NotificationRepository notificationRepository;
    private final ImageUrlResolver imageUrlResolver;

    @Transactional(readOnly = true)
    public ChallengeSummaryResult getChallengeSummary(Long memberId, Long groupId) {
        GroupMember currentMember = validateGroupMembership(memberId, groupId);
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = monthStart.plusMonths(1);
        List<GroupMember> joinedMembers = getJoinedGroupMembers(groupId);
        List<ActivityRecord> monthlyRecords = activityRecordRepository.findActiveGroupRecordsBetween(
            groupId,
            monthStart.atStartOfDay(),
            monthEnd.atStartOfDay(),
            GroupMemberStatus.JOINED
        );

        int daysTogether = daysTogether(currentMember.getJoinedAt().toLocalDate(), today);
        int allMemberRecordedDays = allMemberRecordedDays(monthlyRecords, joinedMembers);
        boolean hasStartedStreak = hasStartedStreak(groupId, today);
        int monthlyExerciseMinutes = monthlyExerciseMinutes(monthlyRecords);
        int monthlyCompletedChallengeCount = countCompletedChallengesBetween(groupId, monthStart, monthEnd);
        return new ChallengeSummaryResult(
            daysTogether,
            allMemberRecordedDays,
            hasStartedStreak,
            monthlyExerciseMinutes,
            monthlyCompletedChallengeCount
        );
    }

    @Transactional(readOnly = true)
    public NudgeTargetListResult getNudgeTargets(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        LocalDate today = LocalDate.now();
        List<GroupMember> targetMembers = getJoinedGroupMembers(groupId)
            .stream()
            .filter(groupMember -> !groupMember.getMemberId().equals(memberId))
            .toList();
        Set<Long> recordedMemberIds = findRecordedMemberIdsOn(groupId, today);
        Set<Long> nudgedMemberIds = findNudgedMemberIds(memberId, groupId, targetMembers, today);
        return new NudgeTargetListResult(targetMembers.stream()
            .map(groupMember -> toNudgeTarget(groupMember, recordedMemberIds, nudgedMemberIds))
            .toList());
    }

    @Transactional
    public NudgeResult nudgeMember(Long senderMemberId, Long groupId, Long receiverMemberId) {
        if (senderMemberId.equals(receiverMemberId)) {
            throw new GeneralException(ErrorStatus.CHALLENGE_VALIDATION_FAILED);
        }
        GroupMember sender = validateGroupMembership(senderMemberId, groupId);
        validateMember(receiverMemberId);
        validateGroupMembership(receiverMemberId, groupId);
        LocalDate today = LocalDate.now();
        if (hasNudgedOn(senderMemberId, groupId, receiverMemberId, today)) {
            throw new GeneralException(ErrorStatus.CHALLENGE_NUDGE_ALREADY_SENT);
        }

        notificationRequestService.requestBuddyNudge(new BuddyNudgeNotificationCommand(
            groupId,
            sender.getMemberId(),
            sender.getDisplayNickname(),
            receiverMemberId,
            today.toString()
        ));
        return new NudgeResult(true, NudgeButtonStatus.NUDGED);
    }

    private boolean hasNudgedOn(Long senderMemberId, Long groupId, Long receiverMemberId, LocalDate date) {
        String dateKey = date.toString();
        return notificationRepository.existsByDedupeKeyAndDeletedAtIsNull(
            BuddyNudgeDedupeKey.create(groupId, senderMemberId, receiverMemberId, dateKey)
        ) || notificationRepository.existsByDedupeKeyAndReferenceIdAndDeletedAtIsNull(
            BuddyNudgeDedupeKey.legacy(senderMemberId, receiverMemberId, dateKey),
            groupId
        );
    }

    private Set<Long> findRecordedMemberIdsOn(Long groupId, LocalDate date) {
        return activityRecordRepository.findActiveGroupRecordsBetween(
                groupId,
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
                GroupMemberStatus.JOINED
            )
            .stream()
            .map(ActivityRecord::getMemberId)
            .collect(Collectors.toSet());
    }

    private NudgeTargetResult toNudgeTarget(
        GroupMember groupMember,
        Set<Long> recordedMemberIds,
        Set<Long> nudgedMemberIds
    ) {
        boolean recordedToday = recordedMemberIds.contains(groupMember.getMemberId());
        boolean nudgedToday = nudgedMemberIds.contains(groupMember.getMemberId());
        return new NudgeTargetResult(
            groupMember.getMemberId(),
            groupMember.getDisplayNickname(),
            imageUrlResolver.resolve(groupMember.getDisplayProfileImageKey()),
            recordedToday,
            nudgedToday,
            resolveNudgeButtonStatus(recordedToday, nudgedToday)
        );
    }

    private int countCompletedChallengesBetween(Long groupId, LocalDate startDate, LocalDate endDate) {
        return Math.toIntExact(groupChallengeRepository
            .countByGroupIdAndGroupChallengeStatusAndCompletedAtGreaterThanEqualAndCompletedAtLessThanAndDeletedAtIsNull(
                groupId,
                GroupChallengeStatus.COMPLETED,
                startDate.atStartOfDay(),
                endDate.atStartOfDay()
            ));
    }

    private NudgeButtonStatus resolveNudgeButtonStatus(boolean recordedToday, boolean nudgedToday) {
        if (recordedToday) {
            return NudgeButtonStatus.RECORDED;
        }
        if (nudgedToday) {
            return NudgeButtonStatus.NUDGED;
        }
        return NudgeButtonStatus.AVAILABLE;
    }

    private Set<Long> findNudgedMemberIds(
        Long senderMemberId,
        Long groupId,
        List<GroupMember> targetMembers,
        LocalDate today
    ) {
        if (targetMembers.isEmpty()) {
            return Set.of();
        }
        String date = today.toString();
        LocalDateTime startAt = today.atStartOfDay();
        LocalDateTime endAt = today.plusDays(1).atStartOfDay();
        Set<String> nudgeDedupeKeys = targetMembers.stream()
            .flatMap(targetMember -> Stream.of(
                BuddyNudgeDedupeKey.create(groupId, senderMemberId, targetMember.getMemberId(), date),
                BuddyNudgeDedupeKey.legacy(senderMemberId, targetMember.getMemberId(), date)
            ))
            .collect(Collectors.toSet());
        return notificationRepository
            .findByNotificationTypeAndReferenceIdAndReceiverMemberIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThanAndDeletedAtIsNull(
                NotificationType.BUDDY_NUDGE,
                groupId,
                targetMembers.stream().map(GroupMember::getMemberId).toList(),
                startAt,
                endAt
            )
            .stream()
            .filter(notification -> nudgeDedupeKeys.contains(notification.getDedupeKey()))
            .map(notification -> notification.getReceiverMemberId())
            .collect(Collectors.toSet());
    }

    private GroupMember validateGroupMembership(Long memberId, Long groupId) {
        validateMember(memberId);
        modyGroupRepository.findById(groupId)
            .filter(ModyGroup::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_NOT_FOUND));
        return groupMemberRepository.findByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
                memberId,
                groupId,
                GroupMemberStatus.JOINED
            )
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND));
    }

    private void validateMember(Long memberId) {
        memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private List<GroupMember> getJoinedGroupMembers(Long groupId) {
        return groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            groupId,
            GroupMemberStatus.JOINED
        );
    }

    private int daysTogether(LocalDate joinedOn, LocalDate today) {
        return Math.toIntExact(ChronoUnit.DAYS.between(joinedOn, today) + 1);
    }

    private int allMemberRecordedDays(List<ActivityRecord> monthlyRecords, List<GroupMember> joinedMembers) {
        Set<Long> joinedMemberIds = joinedMembers.stream()
            .map(GroupMember::getMemberId)
            .collect(Collectors.toSet());
        if (joinedMemberIds.isEmpty()) {
            return 0;
        }
        Map<LocalDate, Set<Long>> recordedMemberIdsByDate = monthlyRecords.stream()
            .collect(Collectors.groupingBy(
                record -> record.getUploadedAt().toLocalDate(),
                Collectors.mapping(ActivityRecord::getMemberId, Collectors.toSet())
            ));
        return Math.toIntExact(recordedMemberIdsByDate.values()
            .stream()
            .filter(recordedMemberIds -> recordedMemberIds.containsAll(joinedMemberIds))
            .count());
    }

    private int monthlyExerciseMinutes(List<ActivityRecord> monthlyRecords) {
        return monthlyRecords.stream()
            .filter(record -> record.getRecordType() == RecordType.EXERCISE)
            .map(ActivityRecord::getExerciseDurationMinutes)
            .filter(minutes -> minutes != null)
            .mapToInt(Integer::intValue)
            .sum();
    }

    private boolean hasStartedStreak(Long groupId, LocalDate today) {
        List<GroupMember> groupMemberHistory = groupMemberRepository.findByGroupIdOrderByJoinedAtAsc(groupId);
        LocalDate historyStart = groupMemberHistory.stream()
            .map(groupMember -> groupMember.getJoinedAt().toLocalDate())
            .min(LocalDate::compareTo)
            .orElse(today);
        List<ActivityRecord> groupRecordHistory = activityRecordRepository.findGroupRecordsBetween(
            groupId,
            historyStart.atStartOfDay(),
            today.plusDays(1).atStartOfDay()
        );
        Map<LocalDate, Set<Long>> recordedMemberIdsByDate = groupRecordHistory.stream()
            .collect(Collectors.groupingBy(
                record -> record.getUploadedAt().toLocalDate(),
                Collectors.mapping(ActivityRecord::getMemberId, Collectors.toSet())
            ));
        return recordedMemberIdsByDate.entrySet().stream()
            .anyMatch(entry -> allActiveMembersRecordedOn(
                groupMemberHistory,
                entry.getKey(),
                entry.getValue()
            ));
    }

    private boolean allActiveMembersRecordedOn(
        List<GroupMember> groupMemberHistory,
        LocalDate recordDate,
        Set<Long> recordedMemberIds
    ) {
        Set<Long> activeMemberIds = groupMemberHistory.stream()
            .filter(groupMember -> isActiveOn(groupMember, recordDate))
            .map(GroupMember::getMemberId)
            .collect(Collectors.toSet());
        return !activeMemberIds.isEmpty() && recordedMemberIds.containsAll(activeMemberIds);
    }

    private boolean isActiveOn(GroupMember groupMember, LocalDate date) {
        LocalDate joinedDate = groupMember.getJoinedAt().toLocalDate();
        LocalDate leftDate = groupMember.getLeftAt() == null ? null : groupMember.getLeftAt().toLocalDate();
        return !joinedDate.isAfter(date) && (leftDate == null || leftDate.isAfter(date));
    }
}
