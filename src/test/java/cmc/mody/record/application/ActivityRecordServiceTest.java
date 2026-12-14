package cmc.mody.record.application;

import cmc.mody.notification.application.dto.BuddyRecordCreatedNotificationCommand;
import cmc.mody.notification.application.dto.CommentCreatedNotificationCommand;
import cmc.mody.record.application.dto.ActivityCalendarResult;
import cmc.mody.record.application.dto.ActivityDayResult;
import cmc.mody.record.application.dto.CommentCreateCommand;
import cmc.mody.record.application.dto.CommentCreateResult;
import cmc.mody.record.application.dto.CommentCursorResult;
import cmc.mody.record.application.dto.ImageCropRegionCommand;
import cmc.mody.record.application.dto.RecordCursorResult;
import cmc.mody.record.application.dto.RecordDetailPageResult;
import cmc.mody.record.application.dto.RecordDetailResult;
import cmc.mody.record.application.dto.RecordSummaryResult;
import cmc.mody.record.application.dto.CursorRequest;
import cmc.mody.common.image.ImageVariantLookup;
import cmc.mody.common.image.ImageVariantProperties;
import cmc.mody.common.image.PhotoUrlResolver;
import cmc.mody.common.image.ImageVariantRepository;
import org.springframework.context.ApplicationEventPublisher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.common.upload.ImageUrlResolver;
import cmc.mody.common.upload.UploadProperties;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.application.NotificationRequestService;
import cmc.mody.notification.domain.NotificationType;
import cmc.mody.record.application.dto.RecordCreateCommand;
import cmc.mody.record.application.dto.RecordCreateResult;
import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.ActivityRecordGroup;
import cmc.mody.record.domain.RecordComment;
import cmc.mody.record.domain.RecordType;
import cmc.mody.record.domain.RecordViewHistory;
import cmc.mody.record.infrastructure.repository.ActivityRecordGroupRepository;
import cmc.mody.record.infrastructure.repository.ActivityRecordRepository;
import cmc.mody.record.infrastructure.repository.RecordCommentRepository;
import cmc.mody.record.infrastructure.repository.RecordViewHistoryRepository;
import org.springframework.data.domain.PageRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActivityRecordServiceTest {
    @Mock
    private IdGenerator idGenerator;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private ModyGroupRepository modyGroupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private ActivityRecordRepository activityRecordRepository;

    @Mock
    private ActivityRecordGroupRepository activityRecordGroupRepository;

    @Mock
    private RecordCommentRepository recordCommentRepository;

    @Mock
    private NotificationRequestService notificationRequestService;

    @Mock
    private RecordViewHistoryRepository recordViewHistoryRepository;

    @Mock
    private ImageVariantRepository imageVariantRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Captor
    private ArgumentCaptor<ActivityRecord> activityRecordCaptor;

    @Captor
    private ArgumentCaptor<ActivityRecordGroup> activityRecordGroupCaptor;

    @Captor
    private ArgumentCaptor<RecordComment> recordCommentCaptor;

    @Captor
    private ArgumentCaptor<RecordViewHistory> recordViewHistoryCaptor;

    @Test
    @DisplayName("주간 활동 여부는 기준 날짜가 속한 일요일부터 토요일까지 그룹 전체 기록 여부를 반환한다.")
    void getActivityCalendar() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(activityRecordRepository.findActiveGroupRecordsBetween(
            10L,
            LocalDateTime.of(2026, 7, 12, 0, 0),
            LocalDateTime.of(2026, 7, 19, 0, 0),
            GroupMemberStatus.JOINED
        )).willReturn(List.of(
            mealRecord(100L, LocalDateTime.of(2026, 7, 13, 12, 30)),
            exerciseRecord(101L, LocalDateTime.of(2026, 7, 13, 20, 0)),
            exerciseRecord(102L, LocalDateTime.of(2026, 7, 15, 21, 0))
        ));

        ActivityCalendarResult result = service.getActivityCalendar(
            1L,
            10L,
            LocalDate.of(2026, 7, 13)
        );

        assertThat(result.weekStartDate()).isEqualTo(LocalDate.of(2026, 7, 12));
        assertThat(result.weekEndDate()).isEqualTo(LocalDate.of(2026, 7, 18));
        assertThat(result.days()).hasSize(7);
        assertThat(result.days())
            .extracting(ActivityDayResult::date)
            .containsExactly(
                LocalDate.of(2026, 7, 12),
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 14),
                LocalDate.of(2026, 7, 15),
                LocalDate.of(2026, 7, 16),
                LocalDate.of(2026, 7, 17),
                LocalDate.of(2026, 7, 18)
            );
        assertThat(result.days())
            .extracting(ActivityDayResult::hasRecord)
            .containsExactly(false, true, false, true, false, false, false);
    }

    @Test
    @DisplayName("날짜별 기록은 커서 기반으로 조회하고 작성자 표시 정보를 함께 반환한다.")
    void getRecords() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(activityRecordRepository.findActiveGroupRecordsByCursor(
            org.mockito.ArgumentMatchers.eq(10L),
            org.mockito.ArgumentMatchers.eq(LocalDateTime.of(2026, 7, 1, 0, 0)),
            org.mockito.ArgumentMatchers.eq(LocalDateTime.of(2026, 7, 2, 0, 0)),
            org.mockito.ArgumentMatchers.isNull(),
            org.mockito.ArgumentMatchers.eq(GroupMemberStatus.JOINED),
            any()
        )).willReturn(List.of(
            mealRecord(103L, LocalDateTime.of(2026, 7, 1, 12, 30)),
            exerciseRecord(102L, LocalDateTime.of(2026, 7, 1, 20, 0)),
            mealRecord(101L, LocalDateTime.of(2026, 7, 1, 8, 0))
        ));
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(new GroupMember(
            20L,
            1L,
            10L,
            "민석",
            "profiles/member-1.jpg",
            LocalDateTime.of(2026, 6, 1, 0, 0)
        )));
        given(activityRecordRepository.findActiveGroupRecordsByMemberBefore(
            10L,
            1L,
            LocalDateTime.of(2026, 7, 2, 0, 0),
            GroupMemberStatus.JOINED
        )).willReturn(List.of(
            mealRecord(103L, LocalDateTime.of(2026, 7, 1, 12, 30)),
            exerciseRecord(90L, LocalDateTime.of(2026, 6, 30, 20, 0))
        ));

        RecordCursorResult result = service.getRecords(
            1L,
            10L,
            LocalDate.of(2026, 7, 1),
            CursorRequest.of(null, 2)
        );

        assertThat(result.records()).hasSize(2);
        assertThat(result.nextCursor()).isEqualTo(102L);
        assertThat(result.hasNext()).isTrue();
        RecordSummaryResult firstRecord = result.records().get(0);
        assertThat(firstRecord.recordId()).isEqualTo(103L);
        assertThat(firstRecord.nickname()).isEqualTo("민석");
        assertThat(firstRecord.profileImageUrl()).isEqualTo("https://storage.example.com/profiles/member-1.jpg");
        assertThat(firstRecord.imageUrl()).isEqualTo("https://storage.example.com/records/1/2026/07/meal.jpg");
        assertThat(firstRecord.recordingStreakDays()).isEqualTo(2);
    }

    @Test
    @DisplayName("기록 상세는 작성자의 해당 날짜 기록 목록과 현재 위치를 반환한다.")
    void getRecordDetail() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(activityRecordRepository.findById(100L))
            .willReturn(Optional.of(mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(
            new GroupMember(20L, 1L, 10L, "민석", "profiles/member-1.jpg", LocalDateTime.of(2026, 6, 1, 0, 0)),
            new GroupMember(21L, 2L, 10L, "친구", "profiles/member-2.jpg", LocalDateTime.of(2026, 6, 2, 0, 0))
        ));
        given(activityRecordRepository.findActiveRecordsForDetailCarousel(
            10L,
            1L,
            LocalDateTime.of(2026, 7, 1, 0, 0),
            LocalDateTime.of(2026, 7, 2, 0, 0),
            99L,
            GroupMemberStatus.JOINED,
            PageRequest.of(0, 21)
        ))
            .willReturn(List.of(
                mealRecord(99L, LocalDateTime.of(2026, 7, 1, 8, 0)),
                mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30)),
                exerciseRecord(101L, LocalDateTime.of(2026, 7, 1, 20, 0))
            ));
        given(activityRecordRepository.countActiveRecordsForDetailCarousel(
            10L,
            1L,
            LocalDateTime.of(2026, 7, 1, 0, 0),
            LocalDateTime.of(2026, 7, 2, 0, 0),
            GroupMemberStatus.JOINED
        )).willReturn(3L);
        given(recordViewHistoryRepository.findByViewerMemberIdAndGroupIdAndWriterMemberIdAndDeletedAtIsNull(
            1L,
            10L,
            1L
        )).willReturn(Optional.empty());
        given(idGenerator.nextId()).willReturn(300L);
        given(recordViewHistoryRepository.save(any(RecordViewHistory.class)))
            .willAnswer(invocation -> invocation.getArgument(0));

        RecordDetailPageResult result = service.getRecordDetail(1L, 10L, 100L, CursorRequest.of(null, 20));

        assertThat(result.totalCount()).isEqualTo(3);
        assertThat(result.currentIndex()).isEqualTo(1);
        assertThat(result.records()).hasSize(3);
        assertThat(result.records().get(1).recordId()).isEqualTo(100L);
        assertThat(result.records().get(1).nickname()).isEqualTo("민석");
        assertThat(result.records().get(1).profileImageUrl())
            .isEqualTo("https://storage.example.com/profiles/member-1.jpg");
        assertThat(result.records().get(1).imageUrl()).isEqualTo("https://storage.example.com/records/1/2026/07/meal.jpg");
        assertThat(result.records().get(2).recordType()).isEqualTo(RecordType.EXERCISE);
        assertThat(result.records()).allMatch(RecordDetailResult::isMine);
        then(recordViewHistoryRepository).should().save(recordViewHistoryCaptor.capture());
        assertThat(recordViewHistoryCaptor.getValue().getViewerMemberId()).isEqualTo(1L);
        assertThat(recordViewHistoryCaptor.getValue().getGroupId()).isEqualTo(10L);
        assertThat(recordViewHistoryCaptor.getValue().getWriterMemberId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("기록 댓글은 커서 기반으로 조회하고 작성자 프로필과 내 댓글 여부를 반환한다.")
    void getRecordComments() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(activityRecordRepository.findById(100L))
            .willReturn(Optional.of(mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(
            new GroupMember(20L, 1L, 10L, "민석", "profiles/member-1.jpg", LocalDateTime.of(2026, 6, 1, 0, 0)),
            new GroupMember(21L, 2L, 10L, "친구", "profiles/member-2.jpg", LocalDateTime.of(2026, 6, 2, 0, 0))
        ));
        given(recordCommentRepository.findActiveCommentsByCursor(
            org.mockito.ArgumentMatchers.eq(100L),
            org.mockito.ArgumentMatchers.eq(10L),
            org.mockito.ArgumentMatchers.eq(1L),
            org.mockito.ArgumentMatchers.isNull(),
            org.mockito.ArgumentMatchers.eq(GroupMemberStatus.JOINED),
            any()
        )).willReturn(List.of(
            new RecordComment(200L, 100L, 10L, 2L, "좋다"),
            new RecordComment(201L, 100L, 10L, 1L, "고마워"),
            new RecordComment(202L, 100L, 10L, 2L, "또 올려줘")
        ));

        CommentCursorResult result = service.getRecordComments(1L, 10L, 100L, CursorRequest.of(null, 2));

        assertThat(result.comments()).hasSize(2);
        assertThat(result.nextCursor()).isEqualTo(201L);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.comments().get(0).memberId()).isEqualTo(2L);
        assertThat(result.comments().get(0).nickname()).isEqualTo("친구");
        assertThat(result.comments().get(0).profileImageUrl())
            .isEqualTo("https://storage.example.com/profiles/member-2.jpg");
        assertThat(result.comments().get(0).isMine()).isFalse();
        assertThat(result.comments().get(1).memberId()).isEqualTo(1L);
        assertThat(result.comments().get(1).isMine()).isTrue();
    }

    @Test
    @DisplayName("기록 작성자가 그룹을 나갔으면 상세를 조회할 수 없다.")
    void getRecordDetailRecordWriterLeft() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(activityRecordRepository.findById(100L))
            .willReturn(Optional.of(mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of());

        assertThatThrownBy(() -> service.getRecordDetail(1L, 10L, 100L, CursorRequest.of(null, 20)))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.RECORD_NOT_FOUND));
    }

    @Test
    @DisplayName("식사 기록을 생성하면 원본 기록과 가입한 모든 그룹 노출 매핑을 저장한다.")
    void createMealRecord() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(groupMemberRepository.findByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(
            new GroupMember(20L, 1L, 10L, "민석", null, LocalDateTime.of(2026, 6, 1, 0, 0)),
            new GroupMember(21L, 1L, 11L, "민석", null, LocalDateTime.of(2026, 6, 2, 0, 0))
        ));
        given(idGenerator.nextId()).willReturn(100L, 1000L, 1001L);
        given(activityRecordRepository.save(any(ActivityRecord.class)))
            .willAnswer(invocation -> invocation.getArgument(0));
        given(activityRecordGroupRepository.save(any(ActivityRecordGroup.class)))
            .willAnswer(invocation -> invocation.getArgument(0));

        RecordCreateResult result = service.createRecord(1L, new RecordCreateCommand(
            RecordType.MEAL,
            "records/1/2026/07/4111584723968.jpg",
            LocalTime.of(12, 30),
            "샐러드",
            null,
            null,
            new ImageCropRegionCommand(
                new BigDecimal("0.22985781990521326"),
                new BigDecimal("0.3815165876777251"),
                new BigDecimal("0.5402843601895736"),
                new BigDecimal("0.23696682464454974")
            )
        ));

        assertThat(result.recordId()).isEqualTo(100L);
        assertThat(result.groupIds()).containsExactly(10L, 11L);
        then(activityRecordRepository).should().save(activityRecordCaptor.capture());
        ActivityRecord savedRecord = activityRecordCaptor.getValue();
        assertThat(savedRecord.getMemberId()).isEqualTo(1L);
        assertThat(savedRecord.getGroupId()).isNull();
        assertThat(savedRecord.getRecordType()).isEqualTo(RecordType.MEAL);
        assertThat(savedRecord.getMealTime()).isEqualTo(LocalTime.of(12, 30));
        assertThat(savedRecord.getMenu()).isEqualTo("샐러드");
        assertThat(savedRecord.getExerciseDurationMinutes()).isNull();
        assertThat(savedRecord.getExerciseName()).isNull();
        assertThat(savedRecord.getImageKey()).isEqualTo("records/1/2026/07/4111584723968.jpg");
        assertThat(savedRecord.getImageCrop().getX()).isEqualByComparingTo("0.22985781990521326");
        assertThat(savedRecord.getImageCrop().getY()).isEqualByComparingTo("0.3815165876777251");
        assertThat(savedRecord.getImageCrop().getWidth()).isEqualByComparingTo("0.5402843601895736");
        assertThat(savedRecord.getImageCrop().getHeight()).isEqualByComparingTo("0.23696682464454974");
        assertThat(savedRecord.getUploadedAt()).isNotNull();
        then(activityRecordGroupRepository).should(org.mockito.Mockito.times(2))
            .save(activityRecordGroupCaptor.capture());
        assertThat(activityRecordGroupCaptor.getAllValues())
            .extracting(ActivityRecordGroup::getGroupId)
            .containsExactly(10L, 11L);
        then(notificationRequestService).should()
            .requestBuddyRecordCreated(
                new BuddyRecordCreatedNotificationCommand(
                    NotificationType.BUDDY_MEAL_RECORDED, 10L, 100L, 1L, "민석", savedRecord.recordedOn()));
        then(notificationRequestService).should()
            .requestBuddyRecordCreated(
                new BuddyRecordCreatedNotificationCommand(
                    NotificationType.BUDDY_MEAL_RECORDED, 11L, 100L, 1L, "민석", savedRecord.recordedOn()));
    }

    @Test
    @DisplayName("운동 기록을 생성하면 운동 필드만 저장한다.")
    void createExerciseRecord() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(groupMemberRepository.findByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(new GroupMember(20L, 1L, 10L, "민석", null, LocalDateTime.of(2026, 6, 1, 0, 0))));
        given(idGenerator.nextId()).willReturn(101L, 1002L);
        given(activityRecordRepository.save(any(ActivityRecord.class)))
            .willAnswer(invocation -> invocation.getArgument(0));
        given(activityRecordGroupRepository.save(any(ActivityRecordGroup.class)))
            .willAnswer(invocation -> invocation.getArgument(0));

        RecordCreateResult result = service.createRecord(1L, new RecordCreateCommand(
            RecordType.EXERCISE,
            "records/1/2026/07/4111584723969.jpg",
            null,
            null,
            40,
            "러닝",
            null
        ));

        assertThat(result.recordId()).isEqualTo(101L);
        then(activityRecordRepository).should().save(activityRecordCaptor.capture());
        ActivityRecord savedRecord = activityRecordCaptor.getValue();
        assertThat(savedRecord.getGroupId()).isNull();
        assertThat(savedRecord.getRecordType()).isEqualTo(RecordType.EXERCISE);
        assertThat(savedRecord.getMealTime()).isNull();
        assertThat(savedRecord.getMenu()).isNull();
        assertThat(savedRecord.getExerciseDurationMinutes()).isEqualTo(40);
        assertThat(savedRecord.getExerciseName()).isEqualTo("러닝");
    }

    @Test
    @DisplayName("기록을 삭제하면 모든 그룹 노출과 댓글, 버디 기록 알림을 함께 소프트 삭제한다.")
    void deleteRecord() {
        ActivityRecordService service = service();
        ActivityRecord record = mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30));
        ActivityRecordGroup firstGroup = recordGroup(100L, 10L, 1L, record.getUploadedAt());
        ActivityRecordGroup secondGroup = recordGroup(100L, 11L, 1L, record.getUploadedAt());
        RecordComment firstComment = new RecordComment(200L, 100L, 10L, 2L, "좋다");
        RecordComment secondComment = new RecordComment(201L, 100L, 11L, 3L, "멋져요");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(activityRecordRepository.findById(100L)).willReturn(Optional.of(record));
        given(recordCommentRepository.findByRecordIdInAndDeletedAtIsNull(List.of(100L)))
            .willReturn(List.of(firstComment, secondComment));
        given(activityRecordGroupRepository.findByRecordIdAndDeletedAtIsNull(100L))
            .willReturn(List.of(firstGroup, secondGroup));

        service.deleteRecord(1L, 100L);

        assertThat(record.getDeletedAt()).isNotNull();
        assertThat(firstGroup.getDeletedAt()).isNotNull();
        assertThat(secondGroup.getDeletedAt()).isNotNull();
        assertThat(firstComment.getDeletedAt()).isNotNull();
        assertThat(secondComment.getDeletedAt()).isNotNull();
        then(notificationRequestService).should().cancelBuddyRecordCreated(100L);
    }

    @Test
    @DisplayName("다른 회원의 기록은 삭제할 수 없다.")
    void deleteRecordByAnotherMember() {
        ActivityRecordService service = service();
        ActivityRecord record = ActivityRecord.meal(
            100L,
            2L,
            null,
            LocalTime.of(12, 30),
            "샐러드",
            "records/2/2026/07/meal.jpg",
            LocalDateTime.of(2026, 7, 1, 12, 30)
        );
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(activityRecordRepository.findById(100L)).willReturn(Optional.of(record));

        assertThatThrownBy(() -> service.deleteRecord(1L, 100L))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.RECORD_NOT_FOUND));
        assertThat(record.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("접근 가능한 기록에 댓글을 작성한다.")
    void createComment() {
        ActivityRecordService service = service();
        givenCommentableRecord();

        CommentCreateResult result = service.createComment(
            1L,
            10L,
            100L,
            new CommentCreateCommand("  좋다  ")
        );

        assertThat(result.commentId()).isEqualTo(200L);
        then(recordCommentRepository).should().save(recordCommentCaptor.capture());
        RecordComment savedComment = recordCommentCaptor.getValue();
        assertThat(savedComment.getRecordId()).isEqualTo(100L);
        assertThat(savedComment.getGroupId()).isEqualTo(10L);
        assertThat(savedComment.getMemberId()).isEqualTo(1L);
        assertThat(savedComment.getContent()).isEqualTo("좋다");
        assertThat(savedComment.getEmojiId()).isNull();
        then(notificationRequestService).should().requestCommentCreated(
            new CommentCreatedNotificationCommand(100L, 10L, 200L, 1L, "민석", java.time.LocalDate.of(2026, 7, 1)));
    }

    @Test
    @DisplayName("텍스트 사이 이모지 토큰은 내용 그대로 저장한다.")
    void createInlineEmojiComment() {
        ActivityRecordService service = service();
        givenCommentableRecord();

        service.createComment(
            1L,
            10L,
            100L,
            new CommentCreateCommand(" 오늘도 :mody-fire: 화이팅 :mody-clap: ")
        );

        then(recordCommentRepository).should().save(recordCommentCaptor.capture());
        RecordComment savedComment = recordCommentCaptor.getValue();
        assertThat(savedComment.getContent()).isEqualTo("오늘도 :mody-fire: 화이팅 :mody-clap:");
        assertThat(savedComment.getEmojiId()).isNull();
    }

    @Test
    @DisplayName("내용이 이모지 토큰 하나뿐이면 이모지 댓글로 저장한다.")
    void createSingleEmojiTokenComment() {
        ActivityRecordService service = service();
        givenCommentableRecord();

        service.createComment(1L, 10L, 100L, new CommentCreateCommand(" :mody-heart: "));

        then(recordCommentRepository).should().save(recordCommentCaptor.capture());
        RecordComment savedComment = recordCommentCaptor.getValue();
        assertThat(savedComment.getContent()).isEmpty();
        assertThat(savedComment.getEmojiId()).isEqualTo("heart");
    }

    private void givenCommentableRecord() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(activityRecordRepository.findById(100L))
            .willReturn(Optional.of(mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(new GroupMember(
            20L,
            1L,
            10L,
            "민석",
            "profiles/member-1.jpg",
            LocalDateTime.of(2026, 6, 1, 0, 0)
        )));
        given(idGenerator.nextId()).willReturn(200L);
        given(recordCommentRepository.save(any(RecordComment.class)))
            .willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("본인 댓글을 삭제한다.")
    void deleteComment() {
        ActivityRecordService service = service();
        givenAccessibleRecord();
        RecordComment comment = new RecordComment(200L, 100L, 10L, 1L, "좋다");
        given(recordCommentRepository.findById(200L)).willReturn(Optional.of(comment));

        service.deleteComment(1L, 10L, 100L, 200L);

        assertThat(comment.getDeletedAt()).isNotNull();
        assertThat(comment.isActive()).isFalse();
    }

    @Test
    @DisplayName("다른 회원의 댓글은 삭제할 수 없다.")
    void deleteCommentOfOtherMember() {
        ActivityRecordService service = service();
        givenAccessibleRecord();
        RecordComment comment = new RecordComment(200L, 100L, 10L, 2L, "좋다");
        given(recordCommentRepository.findById(200L)).willReturn(Optional.of(comment));

        assertThatThrownBy(() -> service.deleteComment(1L, 10L, 100L, 200L))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.RECORD_COMMENT_NOT_FOUND));
        assertThat(comment.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("다른 기록의 댓글 id로는 삭제할 수 없다.")
    void deleteCommentOfOtherRecord() {
        ActivityRecordService service = service();
        givenAccessibleRecord();
        RecordComment comment = new RecordComment(200L, 999L, 10L, 1L, "좋다");
        given(recordCommentRepository.findById(200L)).willReturn(Optional.of(comment));

        assertThatThrownBy(() -> service.deleteComment(1L, 10L, 100L, 200L))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.RECORD_COMMENT_NOT_FOUND));
        assertThat(comment.getDeletedAt()).isNull();
    }

    private void givenAccessibleRecord() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(activityRecordRepository.findById(100L))
            .willReturn(Optional.of(mealRecord(100L, LocalDateTime.of(2026, 7, 1, 12, 30))));
        given(activityRecordGroupRepository.findByRecordIdAndGroupIdAndDeletedAtIsNull(100L, 10L))
            .willReturn(Optional.of(recordGroup(100L, 10L, 1L, LocalDateTime.of(2026, 7, 1, 12, 30))));
    }

    @Test
    @DisplayName("없는 기록에는 댓글을 작성할 수 없다.")
    void createCommentRecordNotFound() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(group()));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
        given(activityRecordRepository.findById(100L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.createComment(
            1L,
            10L,
            100L,
            new CommentCreateCommand("좋다")
        ))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.RECORD_NOT_FOUND));
    }

    @Test
    @DisplayName("회원이 없으면 기록을 생성할 수 없다.")
    void createRecordMemberNotFound() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.createRecord(1L, mealCommand()))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Test
    @DisplayName("참여 중인 그룹이 없으면 기록을 생성할 수 없다.")
    void createRecordGroupMemberNotFound() {
        ActivityRecordService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(groupMemberRepository.findByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of());

        assertThatThrownBy(() -> service.createRecord(1L, mealCommand()))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.GROUP_MEMBER_NOT_FOUND));
    }

    private ActivityRecordService service() {
        return new ActivityRecordService(
            idGenerator,
            memberRepository,
            modyGroupRepository,
            groupMemberRepository,
            activityRecordRepository,
            activityRecordGroupRepository,
            recordCommentRepository,
            recordViewHistoryRepository,
            new ImageUrlResolver(new UploadProperties()),
            notificationRequestService,
            new ImageVariantLookup(imageVariantRepository, new ImageUrlResolver(new UploadProperties())),
            new PhotoUrlResolver(
                new ImageUrlResolver(new UploadProperties()),
                new ImageVariantLookup(imageVariantRepository, new ImageUrlResolver(new UploadProperties())),
                new ImageVariantProperties()
            ),
            eventPublisher,
            new RecordRemover(recordCommentRepository, activityRecordGroupRepository)
        );
    }

    private RecordCreateCommand mealCommand() {
        return new RecordCreateCommand(
            RecordType.MEAL,
            "records/1/2026/07/4111584723968.jpg",
            LocalTime.of(12, 30),
            "샐러드",
            null,
            null,
            null
        );
    }

    private ActivityRecordGroup recordGroup(Long recordId, Long groupId, Long memberId, LocalDateTime uploadedAt) {
        return new ActivityRecordGroup(1000L + recordId + groupId, recordId, groupId, memberId, uploadedAt);
    }

    private Member member() {
        return new Member(1L, "민석", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(68.0));
    }

    private ModyGroup group() {
        return new ModyGroup(10L, "ABCD2345", "모디 그룹");
    }

    private ActivityRecord mealRecord(Long id, LocalDateTime uploadedAt) {
        return ActivityRecord.meal(
            id,
            1L,
            10L,
            LocalTime.of(12, 30),
            "샐러드",
            "records/1/2026/07/meal.jpg",
            uploadedAt
        );
    }

    private ActivityRecord exerciseRecord(Long id, LocalDateTime uploadedAt) {
        return ActivityRecord.exercise(
            id,
            1L,
            10L,
            40,
            "러닝",
            "records/1/2026/07/exercise.jpg",
            uploadedAt
        );
    }
}
