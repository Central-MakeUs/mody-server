package cmc.mody.record.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.common.image.ImageVariantLookup;
import cmc.mody.common.image.ImageVariantLookup.ImageVariantUrls;
import cmc.mody.common.image.ImageVariantRequestedEvent;
import cmc.mody.common.image.PhotoUrlResolver;
import cmc.mody.common.upload.ImageUrlResolver;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.application.NotificationRequestService;
import cmc.mody.notification.application.dto.BuddyRecordCreatedNotificationCommand;
import cmc.mody.notification.application.dto.CommentCreatedNotificationCommand;
import cmc.mody.notification.domain.NotificationType;
import cmc.mody.record.application.dto.ActivityCalendarResult;
import cmc.mody.record.application.dto.CommentCreateCommand;
import cmc.mody.record.application.dto.CommentCreateResult;
import cmc.mody.record.application.dto.CommentCursorResult;
import cmc.mody.record.application.dto.CommentResult;
import cmc.mody.record.application.dto.CursorPage;
import cmc.mody.record.application.dto.CursorRequest;
import cmc.mody.record.application.dto.ImageCropRegionResult;
import cmc.mody.record.application.dto.RecordCreateCommand;
import cmc.mody.record.application.dto.RecordCreateResult;
import cmc.mody.record.application.dto.RecordCursorResult;
import cmc.mody.record.application.dto.RecordDetailPageResult;
import cmc.mody.record.application.dto.RecordDetailResult;
import cmc.mody.record.application.dto.RecordSummaryResult;
import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.ActivityRecordGroup;
import cmc.mody.record.domain.RecordComment;
import cmc.mody.record.domain.RecordType;
import cmc.mody.record.domain.RecordViewHistory;
import cmc.mody.record.domain.RecordingStreak;
import cmc.mody.record.infrastructure.repository.ActivityRecordGroupRepository;
import cmc.mody.record.infrastructure.repository.ActivityRecordRepository;
import cmc.mody.record.infrastructure.repository.RecordCommentRepository;
import cmc.mody.record.infrastructure.repository.RecordViewHistoryRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityRecordService {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final ModyGroupRepository modyGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ActivityRecordRepository activityRecordRepository;
    private final ActivityRecordGroupRepository activityRecordGroupRepository;
    private final RecordCommentRepository recordCommentRepository;
    private final RecordViewHistoryRepository recordViewHistoryRepository;
    private final ImageUrlResolver imageUrlResolver;
    private final NotificationRequestService notificationRequestService;
    private final ImageVariantLookup imageVariantLookup;
    private final PhotoUrlResolver photoUrlResolver;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public ActivityCalendarResult getActivityCalendar(Long memberId, Long groupId, LocalDate baseDate) {
        getMember(memberId);
        validateGroupMembership(memberId, groupId);
        LocalDate weekStartDate = sundayOfWeek(baseDate);
        Set<LocalDate> recordedDates = findRecordedDatesInWeek(groupId, weekStartDate);
        return ActivityCalendarResult.of(weekStartDate, recordedDates);
    }

    private LocalDate sundayOfWeek(LocalDate date) {
        return date.minusDays(date.getDayOfWeek().getValue() % 7L);
    }

    private Set<LocalDate> findRecordedDatesInWeek(Long groupId, LocalDate weekStartDate) {
        return activityRecordRepository.findActiveGroupRecordsBetween(
                groupId,
                weekStartDate.atStartOfDay(),
                weekStartDate.plusDays(7).atStartOfDay(),
                GroupMemberStatus.JOINED
            )
            .stream()
            .map(ActivityRecord::recordedOn)
            .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public RecordCursorResult getRecords(Long memberId, Long groupId, LocalDate date, CursorRequest cursorRequest) {
        getMember(memberId);
        validateGroupMembership(memberId, groupId);
        CursorPage<ActivityRecord> page = findGroupRecordsOn(groupId, date, cursorRequest);
        Map<Long, GroupMember> groupMembers = getJoinedGroupMembers(groupId);
        Map<Long, Integer> streakDaysByWriter = countStreakDaysByWriter(groupId, date, page.items());
        Map<String, ImageVariantUrls> variants = findImageVariants(page.items());
        return RecordCursorResult.from(page.map(record -> toRecordSummary(
            record,
            groupMembers.get(record.getMemberId()),
            streakDaysByWriter.getOrDefault(record.getMemberId(), 0),
            ImageVariantLookup.of(variants, record.getImageKey())
        )));
    }

    private CursorPage<ActivityRecord> findGroupRecordsOn(Long groupId, LocalDate date, CursorRequest cursorRequest) {
        List<ActivityRecord> fetched = activityRecordRepository.findActiveGroupRecordsByCursor(
            groupId,
            date.atStartOfDay(),
            date.plusDays(1).atStartOfDay(),
            cursorRequest.cursor(),
            GroupMemberStatus.JOINED,
            PageRequest.of(0, cursorRequest.size() + 1)
        );
        return CursorPage.of(fetched, cursorRequest.size(), ActivityRecord::getId);
    }

    private Map<Long, Integer> countStreakDaysByWriter(Long groupId, LocalDate date, List<ActivityRecord> records) {
        return records.stream()
            .map(ActivityRecord::getMemberId)
            .distinct()
            .collect(Collectors.toMap(Function.identity(), writerId -> countStreakDays(groupId, writerId, date)));
    }

    private int countStreakDays(Long groupId, Long writerMemberId, LocalDate baseDate) {
        List<LocalDate> recordedDates = activityRecordRepository.findActiveGroupRecordsByMemberBefore(
                groupId,
                writerMemberId,
                baseDate.plusDays(1).atStartOfDay(),
                GroupMemberStatus.JOINED
            )
            .stream()
            .map(ActivityRecord::recordedOn)
            .distinct()
            .toList();
        return RecordingStreak.count(recordedDates, baseDate);
    }

    private RecordSummaryResult toRecordSummary(
        ActivityRecord record,
        GroupMember writer,
        int recordingStreakDays,
        ImageVariantUrls variant
    ) {
        return new RecordSummaryResult(
            record.getId(),
            record.getRecordType(),
            record.getMemberId(),
            writer == null ? null : writer.getDisplayNickname(),
            writer == null ? null : imageUrlResolver.resolve(writer.getDisplayProfileImageKey()),
            record.recordedTime(),
            record.getMenu(),
            record.getExerciseDurationMinutes(),
            record.getExerciseName(),
            photoUrlResolver.list(record.getImageKey(), variant),
            variant.thumbnailUrl(),
            variant.displayUrl(),
            ImageCropRegionResult.from(record.getImageCrop()),
            recordingStreakDays
        );
    }

    /** 상세 화면은 같은 작성자가 같은 날 올린 기록을 넘겨 볼 수 있다. 열면 작성자 기록을 본 것으로 남긴다. */
    @Transactional
    public RecordDetailPageResult getRecordDetail(
        Long memberId,
        Long groupId,
        Long recordId,
        CursorRequest cursorRequest
    ) {
        getMember(memberId);
        ActivityRecord record = getAccessibleRecord(memberId, groupId, recordId);
        GroupMember writer = getJoinedWriterOrThrow(getJoinedGroupMembers(groupId), record);
        updateRecordViewHistory(memberId, groupId, record);

        WriterView writerView = new WriterView(
            writer.getDisplayNickname(),
            imageUrlResolver.resolve(writer.getDisplayProfileImageKey()),
            record.isWrittenBy(memberId)
        );
        return toRecordDetailPage(record, groupId, cursorRequest, writerView);
    }

    private void updateRecordViewHistory(Long viewerMemberId, Long groupId, ActivityRecord record) {
        LocalDateTime viewedAt = LocalDateTime.now();
        recordViewHistoryRepository
            .findByViewerMemberIdAndGroupIdAndWriterMemberIdAndDeletedAtIsNull(
                viewerMemberId,
                groupId,
                record.getMemberId()
            )
            .ifPresentOrElse(
                history -> history.updateLastViewedAt(viewedAt),
                () -> recordViewHistoryRepository.save(new RecordViewHistory(
                    idGenerator.nextId(),
                    viewerMemberId,
                    groupId,
                    record.getMemberId(),
                    viewedAt
                ))
            );
    }

    private RecordDetailPageResult toRecordDetailPage(
        ActivityRecord record,
        Long groupId,
        CursorRequest cursorRequest,
        WriterView writer
    ) {
        CursorPage<ActivityRecord> page = findWriterRecordsOnSameDay(record, groupId, cursorRequest);
        Map<String, ImageVariantUrls> variants = findImageVariants(page.items());
        List<RecordDetailResult> records = page.items().stream()
            .map(found -> toRecordDetail(found, writer, ImageVariantLookup.of(variants, found.getImageKey())))
            .toList();
        return new RecordDetailPageResult(
            (int) countWriterRecordsOnSameDay(record, groupId),
            indexOf(records, record.getId()),
            records,
            page.nextCursor(),
            page.hasNext()
        );
    }

    /** 첫 요청은 연 기록부터 보여주도록 그 기록 id 바로 아래를 커서로 쓴다. */
    private CursorPage<ActivityRecord> findWriterRecordsOnSameDay(
        ActivityRecord record,
        Long groupId,
        CursorRequest cursorRequest
    ) {
        Long cursor = cursorRequest.cursor() == null ? record.getId() - 1 : cursorRequest.cursor();
        LocalDate recordDate = record.recordedOn();
        List<ActivityRecord> fetched = activityRecordRepository.findActiveRecordsForDetailCarousel(
            groupId,
            record.getMemberId(),
            recordDate.atStartOfDay(),
            recordDate.plusDays(1).atStartOfDay(),
            cursor,
            GroupMemberStatus.JOINED,
            PageRequest.of(0, cursorRequest.size() + 1)
        );
        return CursorPage.of(fetched, cursorRequest.size(), ActivityRecord::getId);
    }

    private long countWriterRecordsOnSameDay(ActivityRecord record, Long groupId) {
        LocalDate recordDate = record.recordedOn();
        return activityRecordRepository.countActiveRecordsForDetailCarousel(
            groupId,
            record.getMemberId(),
            recordDate.atStartOfDay(),
            recordDate.plusDays(1).atStartOfDay(),
            GroupMemberStatus.JOINED
        );
    }

    /** 현재 페이지에 연 기록이 없으면 첫 번째를 가리킨다. */
    private int indexOf(List<RecordDetailResult> records, Long recordId) {
        for (int index = 0; index < records.size(); index++) {
            if (records.get(index).recordId().equals(recordId)) {
                return index;
            }
        }
        return 0;
    }

    private RecordDetailResult toRecordDetail(ActivityRecord record, WriterView writer, ImageVariantUrls variant) {
        return new RecordDetailResult(
            record.getId(),
            record.getRecordType(),
            record.getMemberId(),
            writer.nickname(),
            writer.profileImageUrl(),
            record.recordedTime(),
            record.getMenu(),
            record.getExerciseDurationMinutes(),
            record.getExerciseName(),
            photoUrlResolver.display(record.getImageKey(), variant),
            variant.thumbnailUrl(),
            variant.displayUrl(),
            ImageCropRegionResult.from(record.getImageCrop()),
            writer.isMine()
        );
    }

    @Transactional(readOnly = true)
    public CommentCursorResult getRecordComments(
        Long memberId,
        Long groupId,
        Long recordId,
        CursorRequest cursorRequest
    ) {
        Member member = getMember(memberId);
        ActivityRecord record = getAccessibleRecord(memberId, groupId, recordId);
        Map<Long, GroupMember> groupMembers = getJoinedGroupMembers(groupId);
        getJoinedWriterOrThrow(groupMembers, record);

        CursorPage<RecordComment> page = findComments(record, groupId, memberId, cursorRequest);
        return CommentCursorResult.from(page.map(comment -> toCommentResult(comment, member, groupMembers)));
    }

    private CursorPage<RecordComment> findComments(
        ActivityRecord record,
        Long groupId,
        Long viewerMemberId,
        CursorRequest cursorRequest
    ) {
        List<RecordComment> fetched = recordCommentRepository.findActiveCommentsByCursor(
            record.getId(),
            groupId,
            viewerMemberId,
            cursorRequest.cursor(),
            GroupMemberStatus.JOINED,
            PageRequest.of(0, cursorRequest.size() + 1)
        );
        return CursorPage.of(fetched, cursorRequest.size(), RecordComment::getId);
    }

    /** 그룹 없이 조회하면 그룹원 정보가 없으므로 회원 프로필로 보여준다. */
    private CommentResult toCommentResult(
        RecordComment comment,
        Member currentMember,
        Map<Long, GroupMember> groupMembers
    ) {
        if (groupMembers.isEmpty()) {
            return toCommentResult(comment, currentMember.getNickname(), currentMember.getProfileImageKey(), true);
        }
        GroupMember commenter = groupMembers.get(comment.getMemberId());
        if (commenter == null) {
            throw new GeneralException(ErrorStatus.RECORD_NOT_FOUND);
        }
        return toCommentResult(
            comment,
            commenter.getDisplayNickname(),
            commenter.getDisplayProfileImageKey(),
            comment.isWrittenBy(currentMember.getId())
        );
    }

    private CommentResult toCommentResult(
        RecordComment comment,
        String nickname,
        String profileImageKey,
        boolean isMine
    ) {
        return new CommentResult(
            comment.getId(),
            comment.getMemberId(),
            nickname,
            imageUrlResolver.resolve(profileImageKey),
            comment.getContent(),
            comment.getEmojiId(),
            comment.getCreatedAt(),
            isMine
        );
    }

    /** 기록은 회원이 참여한 모든 그룹에 공유하고, 각 그룹의 그룹원에게 알린다. */
    @Transactional
    public RecordCreateResult createRecord(Long memberId, RecordCreateCommand command) {
        Member member = getMember(memberId);
        List<GroupMember> joinedGroups = getJoinedGroupsOrThrow(memberId);

        ActivityRecord record = activityRecordRepository.save(
            command.toEntity(idGenerator.nextId(), memberId, LocalDateTime.now())
        );
        List<Long> groupIds = shareToGroups(record, joinedGroups);
        notifyBuddies(record, joinedGroups, member);
        eventPublisher.publishEvent(new ImageVariantRequestedEvent(record.getImageKey()));

        log.info("record created recordId={} type={} groupIds={} imageKey={} crop={}",
            record.getId(), command.recordType(), groupIds, command.imageKey(), command.imageCropRegion());
        return RecordCreateResult.of(record, groupIds);
    }

    private List<GroupMember> getJoinedGroupsOrThrow(Long memberId) {
        List<GroupMember> joinedGroups = groupMemberRepository
            .findByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(memberId, GroupMemberStatus.JOINED);
        if (joinedGroups.isEmpty()) {
            throw new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND);
        }
        return joinedGroups;
    }

    private List<Long> shareToGroups(ActivityRecord record, List<GroupMember> joinedGroups) {
        List<Long> groupIds = joinedGroups.stream()
            .map(GroupMember::getGroupId)
            .toList();
        groupIds.forEach(groupId ->
            activityRecordGroupRepository.save(ActivityRecordGroup.share(idGenerator.nextId(), record, groupId))
        );
        return groupIds;
    }

    private void notifyBuddies(ActivityRecord record, List<GroupMember> joinedGroups, Member writer) {
        NotificationType notificationType = buddyRecordNotificationType(record.getRecordType());
        joinedGroups.forEach(joinedGroup -> notificationRequestService.requestBuddyRecordCreated(
            new BuddyRecordCreatedNotificationCommand(
                notificationType,
                joinedGroup.getGroupId(),
                record.getId(),
                record.getMemberId(),
                joinedGroup.displayName(writer)
            )
        ));
    }

    private NotificationType buddyRecordNotificationType(RecordType recordType) {
        return recordType == RecordType.MEAL
            ? NotificationType.BUDDY_MEAL_RECORDED
            : NotificationType.BUDDY_EXERCISE_RECORDED;
    }

    /** 기록과 함께 댓글과 그룹 공유를 지우고, 아직 보내지 않은 친구 알림을 취소한다. */
    @Transactional
    public void deleteRecord(Long memberId, Long recordId) {
        getMember(memberId);
        ActivityRecord record = getOwnRecordOrThrow(memberId, recordId);

        recordCommentRepository.findByRecordIdInAndDeletedAtIsNull(List.of(recordId))
            .forEach(RecordComment::delete);
        activityRecordGroupRepository.findByRecordIdAndDeletedAtIsNull(recordId)
            .forEach(ActivityRecordGroup::delete);
        record.delete();
        notificationRequestService.cancelBuddyRecordCreated(recordId);
        log.info("record deleted recordId={}", recordId);
    }

    private ActivityRecord getOwnRecordOrThrow(Long memberId, Long recordId) {
        return activityRecordRepository.findById(recordId)
            .filter(ActivityRecord::isActive)
            .filter(record -> record.isWrittenBy(memberId))
            .orElseThrow(() -> new GeneralException(ErrorStatus.RECORD_NOT_FOUND));
    }

    @Transactional
    public CommentCreateResult createComment(Long memberId, Long groupId, Long recordId, CommentCreateCommand command) {
        Member member = getMember(memberId);
        ActivityRecord record = getAccessibleRecord(memberId, groupId, recordId);
        Map<Long, GroupMember> groupMembers = getJoinedGroupMembers(groupId);
        getJoinedWriterOrThrow(groupMembers, record);

        RecordComment comment = recordCommentRepository.save(
            RecordComment.write(idGenerator.nextId(), recordId, groupId, memberId, command.content())
        );
        notificationRequestService.requestCommentCreated(new CommentCreatedNotificationCommand(
            recordId, groupId, comment.getId(), memberId, commenterNickname(groupMembers, memberId, member)
        ));

        log.info("comment created commentId={} recordId={} groupId={} length={} emojiId={}",
            comment.getId(), recordId, groupId, comment.getContent().length(), comment.getEmojiId());
        return CommentCreateResult.from(comment);
    }

    /** 그룹원이면 그 그룹에서 쓰는 닉네임, 아니면 회원 닉네임이다. */
    private String commenterNickname(Map<Long, GroupMember> groupMembers, Long memberId, Member commenter) {
        GroupMember groupMember = groupMembers.get(memberId);
        return groupMember == null ? commenter.getNickname() : groupMember.getDisplayNickname();
    }

    @Transactional
    public void deleteComment(Long memberId, Long groupId, Long recordId, Long commentId) {
        getMember(memberId);
        getAccessibleRecord(memberId, groupId, recordId);
        RecordComment comment = getOwnCommentOrThrow(memberId, groupId, recordId, commentId);
        comment.delete();
        log.info("comment deleted commentId={} recordId={} groupId={}", commentId, recordId, groupId);
    }

    private RecordComment getOwnCommentOrThrow(Long memberId, Long groupId, Long recordId, Long commentId) {
        return recordCommentRepository.findById(commentId)
            .filter(RecordComment::isActive)
            .filter(comment -> comment.isOn(recordId, groupId))
            .filter(comment -> comment.isWrittenBy(memberId))
            .orElseThrow(() -> new GeneralException(ErrorStatus.RECORD_COMMENT_NOT_FOUND));
    }

    /** 요청 회원이 그룹원이고, 기록이 그 그룹에 공유돼 있어야 볼 수 있다. */
    private ActivityRecord getAccessibleRecord(Long memberId, Long groupId, Long recordId) {
        validateGroupMembership(memberId, groupId);
        ActivityRecord record = activityRecordRepository.findById(recordId)
            .filter(ActivityRecord::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.RECORD_NOT_FOUND));
        activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(recordId, groupId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.RECORD_NOT_FOUND));
        return record;
    }

    /** 작성자가 그룹을 나갔으면 그 그룹에서는 기록을 보여주지 않는다. */
    private GroupMember getJoinedWriterOrThrow(Map<Long, GroupMember> groupMembers, ActivityRecord record) {
        GroupMember writer = groupMembers.get(record.getMemberId());
        if (writer == null) {
            throw new GeneralException(ErrorStatus.RECORD_NOT_FOUND);
        }
        return writer;
    }

    private Map<Long, GroupMember> getJoinedGroupMembers(Long groupId) {
        return groupMemberRepository
            .findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(groupId, GroupMemberStatus.JOINED)
            .stream()
            .collect(Collectors.toMap(GroupMember::getMemberId, Function.identity(), (left, right) -> left));
    }

    private Map<String, ImageVariantUrls> findImageVariants(List<ActivityRecord> records) {
        return imageVariantLookup.findReady(records.stream().map(ActivityRecord::getImageKey).toList());
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private void validateGroupMembership(Long memberId, Long groupId) {
        if (groupId == null) {
            return;
        }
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

    /** 상세 화면의 기록은 모두 같은 작성자라 작성자 정보를 한 번만 만든다. */
    private record WriterView(String nickname, String profileImageUrl, boolean isMine) {
    }
}
