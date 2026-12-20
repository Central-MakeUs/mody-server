package cmc.mody.grouping.application;

import cmc.mody.challenge.application.GlobalWeeklyChallengeService;
import cmc.mody.challenge.application.StepChallengeService;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.common.upload.ImageUrlResolver;
import cmc.mody.grouping.application.dto.GroupCodeResult;
import cmc.mody.grouping.application.dto.GroupCreateCommand;
import cmc.mody.grouping.application.dto.GroupCreateResult;
import cmc.mody.grouping.application.dto.GroupJoinCommand;
import cmc.mody.grouping.application.dto.GroupJoinResult;
import cmc.mody.grouping.application.dto.GroupListResult;
import cmc.mody.grouping.application.dto.GroupMemberListResult;
import cmc.mody.grouping.application.dto.GroupMemberResult;
import cmc.mody.grouping.application.dto.GroupSummaryResult;
import cmc.mody.grouping.domain.GroupJoinPolicy;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.application.NotificationRequestService;
import cmc.mody.record.domain.ActivityRecordGroup;
import cmc.mody.record.domain.RecordComment;
import cmc.mody.record.domain.RecordViewHistory;
import cmc.mody.record.infrastructure.repository.ActivityRecordGroupRepository;
import cmc.mody.record.infrastructure.repository.ActivityRecordRepository;
import cmc.mody.record.infrastructure.repository.RecordCommentRepository;
import cmc.mody.record.infrastructure.repository.RecordViewHistoryRepository;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroupService {
    private static final int GROUP_CODE_LENGTH = 6;
    private static final int MAX_GROUP_CODE_GENERATION_ATTEMPTS = 20;
    private static final char[] GROUP_CODE_CHARS = "0123456789".toCharArray();

    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final ModyGroupRepository modyGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final StepChallengeService stepChallengeService;
    private final GlobalWeeklyChallengeService globalWeeklyChallengeService;
    private final NotificationRequestService notificationRequestService;
    private final ActivityRecordRepository activityRecordRepository;
    private final ActivityRecordGroupRepository activityRecordGroupRepository;
    private final RecordCommentRepository recordCommentRepository;
    private final RecordViewHistoryRepository recordViewHistoryRepository;
    private final ImageUrlResolver imageUrlResolver;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional(readOnly = true)
    public GroupCodeResult generateCode(Long memberId) {
        getMember(memberId);
        return new GroupCodeResult(generateUniqueCode());
    }

    @Transactional
    public GroupCreateResult createGroup(Long memberId, GroupCreateCommand command) {
        Member member = getMember(memberId);
        validateJoinableGroupCount(memberId);

        ModyGroup group = modyGroupRepository.save(
            new ModyGroup(idGenerator.nextId(), generateUniqueCode(), command.name())
        );
        addMember(group, member);
        initializeChallenges(group);

        log.info("group created groupId={}", group.getId());
        return GroupCreateResult.from(group);
    }

    @Transactional
    public GroupJoinResult joinGroup(Long memberId, GroupJoinCommand command) {
        Member member = getMember(memberId);
        ModyGroup group = getGroupByCode(command.code());
        validateNotJoined(memberId, group);
        validateJoinableGroupCount(memberId);
        GroupJoinPolicy.validateGroupCapacity(countJoinedMembers(group));

        addMember(group, member);
        int memberCount = countJoinedMembers(group);
        notifyMemberJoined(group, member);

        log.info("group joined groupId={} memberCount={}", group.getId(), memberCount);
        return GroupJoinResult.of(group, memberCount);
    }

    @Transactional(readOnly = true)
    public GroupListResult getMyGroups(Long memberId) {
        getMember(memberId);
        List<GroupSummaryResult> groups = groupMemberRepository
            .findByMemberIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(memberId, GroupMemberStatus.JOINED)
            .stream()
            .sorted(Comparator.comparing(GroupMember::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(GroupMember::getJoinedAt)
                .thenComparing(GroupMember::getId))
            .map(this::toGroupSummary)
            .toList();
        return new GroupListResult(groups);
    }

    @Transactional
    public void updateMyGroupOrder(Long memberId, List<Long> groupIds) {
        getMember(memberId);
        List<GroupMember> memberships = groupMemberRepository
            .findByMemberIdAndGroupMemberStatusAndDeletedAtIsNullOrderByIdAsc(memberId, GroupMemberStatus.JOINED);
        Set<Long> joinedGroupIds = memberships.stream().map(GroupMember::getGroupId).collect(Collectors.toSet());
        if (groupIds.size() != joinedGroupIds.size() || !joinedGroupIds.equals(new HashSet<>(groupIds))) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }

        for (GroupMember membership : memberships) {
            membership.updateDisplayOrder(groupIds.indexOf(membership.getGroupId()));
        }
    }

    @Transactional(readOnly = true)
    public GroupMemberListResult getGroupMembers(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        List<GroupMemberResult> members = groupMemberRepository
            .findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(groupId, GroupMemberStatus.JOINED)
            .stream()
            .map(groupMember -> toGroupMemberResult(memberId, groupMember))
            .toList();
        return new GroupMemberListResult(members);
    }

    @Transactional
    public void leaveGroup(Long memberId, Long groupId) {
        GroupMember groupMember = getJoinedGroupMember(memberId, groupId);
        deleteGroupRecordsAndComments(memberId, groupId);
        groupMember.leave(LocalDateTime.now());
        log.info("group left groupId={}", groupId);
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private ModyGroup getGroupByCode(String code) {
        return modyGroupRepository.findByCodeAndDeletedAtIsNull(code)
            .or(() -> modyGroupRepository.findByLegacyCodeAndDeletedAtIsNull(code))
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_NOT_FOUND));
    }

    private ModyGroup getActiveGroup(Long groupId) {
        return modyGroupRepository.findById(groupId)
            .filter(ModyGroup::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_NOT_FOUND));
    }

    private GroupMember getJoinedGroupMember(Long memberId, Long groupId) {
        return groupMemberRepository
            .findByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(memberId, groupId, GroupMemberStatus.JOINED)
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND));
    }

    private void validateNotJoined(Long memberId, ModyGroup group) {
        if (isJoined(memberId, group.getId())) {
            throw new GeneralException(ErrorStatus.GROUP_ALREADY_JOINED);
        }
    }

    private void validateJoinableGroupCount(Long memberId) {
        long joinedGroupCount = groupMemberRepository.countByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
            memberId,
            GroupMemberStatus.JOINED
        );
        GroupJoinPolicy.validateJoinableGroupCount(joinedGroupCount);
    }

    private void validateGroupMembership(Long memberId, Long groupId) {
        getActiveGroup(groupId);
        if (!isJoined(memberId, groupId)) {
            throw new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND);
        }
    }

    private boolean isJoined(Long memberId, Long groupId) {
        return groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            memberId,
            groupId,
            GroupMemberStatus.JOINED
        );
    }

    private int countJoinedMembers(ModyGroup group) {
        return (int) groupMemberRepository.countByGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            group.getId(),
            GroupMemberStatus.JOINED
        );
    }

    private void addMember(ModyGroup group, Member member) {
        groupMemberRepository.save(GroupMember.join(idGenerator.nextId(), member, group.getId(), LocalDateTime.now()));
        member.completeGroupOnboarding();
    }

    private void notifyMemberJoined(ModyGroup group, Member member) {
        notificationRequestService.requestGroupMemberJoined(
            group.getId(),
            group.getName(),
            member.getId(),
            member.getNickname()
        );
    }

    private void initializeChallenges(ModyGroup group) {
        stepChallengeService.initializeDefaultStepChallenge(group.getId());
        globalWeeklyChallengeService.initializeForNewGroup(group.getId());
    }

    private GroupSummaryResult toGroupSummary(GroupMember groupMember) {
        ModyGroup group = getActiveGroup(groupMember.getGroupId());
        return new GroupSummaryResult(group.getId(), group.getName(), group.getCode(), countJoinedMembers(group));
    }

    private GroupMemberResult toGroupMemberResult(Long viewerMemberId, GroupMember groupMember) {
        return new GroupMemberResult(
            groupMember.getMemberId(),
            groupMember.getDisplayNickname(),
            imageUrlResolver.resolve(groupMember.getDisplayProfileImageKey()),
            countUnreadRecords(viewerMemberId, groupMember)
        );
    }

    private int countUnreadRecords(Long viewerMemberId, GroupMember writer) {
        if (viewerMemberId.equals(writer.getMemberId())) {
            return 0;
        }
        LocalDateTime lastViewedAt = findLastViewedAt(viewerMemberId, writer);
        long unreadCount = activityRecordRepository.countActiveGroupRecordsAfter(
            writer.getGroupId(),
            writer.getMemberId(),
            lastViewedAt,
            GroupMemberStatus.JOINED
        );
        return Math.toIntExact(unreadCount);
    }

    private LocalDateTime findLastViewedAt(Long viewerMemberId, GroupMember writer) {
        return recordViewHistoryRepository
            .findByViewerMemberIdAndGroupIdAndWriterMemberIdAndDeletedAtIsNull(
                viewerMemberId,
                writer.getGroupId(),
                writer.getMemberId()
            )
            .map(RecordViewHistory::getLastViewedAt)
            .orElse(LocalDateTime.MIN);
    }

    private void deleteGroupRecordsAndComments(Long memberId, Long groupId) {
        deleteSharedRecords(memberId, groupId);
        recordCommentRepository.findActiveCommentsByMemberIdAndGroupId(memberId, groupId)
            .forEach(RecordComment::delete);
        recordViewHistoryRepository.findActiveByMemberIdAndGroupId(memberId, groupId)
            .forEach(RecordViewHistory::delete);
    }

    /** 이 그룹에 공유한 기록과 그 기록에 달린 이 그룹의 댓글을 지운다. */
    private void deleteSharedRecords(Long memberId, Long groupId) {
        List<ActivityRecordGroup> recordGroups =
            activityRecordGroupRepository.findByMemberIdAndGroupIdAndDeletedAtIsNull(memberId, groupId);
        if (recordGroups.isEmpty()) {
            return;
        }
        List<Long> recordIds = recordGroups.stream()
            .map(ActivityRecordGroup::getRecordId)
            .toList();
        recordCommentRepository.findByRecordIdInAndGroupIdAndDeletedAtIsNull(recordIds, groupId)
            .forEach(RecordComment::delete);
        recordGroups.forEach(ActivityRecordGroup::delete);
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_GROUP_CODE_GENERATION_ATTEMPTS; attempt++) {
            String code = randomCode();
            if (!modyGroupRepository.existsByCode(code)) {
                return code;
            }
        }
        throw new GeneralException(ErrorStatus.GROUP_CODE_GENERATION_FAILED);
    }

    private String randomCode() {
        StringBuilder builder = new StringBuilder(GROUP_CODE_LENGTH);
        for (int index = 0; index < GROUP_CODE_LENGTH; index++) {
            builder.append(GROUP_CODE_CHARS[secureRandom.nextInt(GROUP_CODE_CHARS.length)]);
        }
        return builder.toString();
    }
}
