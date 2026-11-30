package cmc.mody.challenge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import cmc.mody.challenge.application.StepChallengeService.StepChallengeChangeCommand;
import cmc.mody.challenge.application.StepChallengeService.StepChallengeChangeResult;
import cmc.mody.challenge.application.StepChallengeService.StepChallengeStatusResult;
import cmc.mody.challenge.application.StepChallengeService.StepRankingListResult;
import cmc.mody.challenge.application.StepChallengeService.StepRecordUpsertCommand;
import cmc.mody.challenge.application.StepChallengeService.StepRecordUpsertResult;
import cmc.mody.challenge.application.StepChallengeService.WalkedRegionListResult;
import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.ChallengeType;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import cmc.mody.challenge.domain.StepChallengeDetail;
import cmc.mody.challenge.domain.StepRecord;
import cmc.mody.challenge.domain.StepSource;
import cmc.mody.challenge.infrastructure.repository.ChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.StepChallengeDetailRepository;
import cmc.mody.challenge.infrastructure.repository.StepRecordRepository;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class StepChallengeServiceTest {
    @Mock
    private IdGenerator idGenerator;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private ModyGroupRepository modyGroupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private ChallengeRepository challengeRepository;

    @Mock
    private StepChallengeDetailRepository stepChallengeDetailRepository;

    @Mock
    private GroupChallengeRepository groupChallengeRepository;

    @Mock
    private StepRecordRepository stepRecordRepository;

    @Mock
    private NotificationRequestService notificationRequestService;

    @Captor
    private ArgumentCaptor<GroupChallenge> groupChallengeCaptor;


    @Test
    @DisplayName("현재 걸음수 챌린지는 그룹 챌린지와 누적 걸음수를 반환한다.")
    void getCurrentStepChallenge() {
        StepChallengeService service = service();
        GroupChallenge groupChallenge = new GroupChallenge(100L, 10L, 1L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        LocalDateTime fetchFromAt = LocalDateTime.of(2026, 8, 6, 14, 40);
        setCreatedAt(groupChallenge, fetchFromAt);
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(groupChallenge));
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(1L, ChallengeType.STEP))
            .willReturn(Optional.of(challenge(1L, "서울-인천")));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(1L))
            .willReturn(Optional.of(stepDetail(1L, "인천", 150_000)));
        given(stepRecordRepository.sumStepCountByGroupChallengeId(100L)).willReturn(34_000L);

        StepChallengeStatusResult result = service.getCurrentStepChallenge(1L, 10L);

        assertThat(result.groupChallengeId()).isEqualTo(100L);
        assertThat(result.title()).isEqualTo("서울-인천");
        assertThat(result.targetStepCount()).isEqualTo(150_000);
        assertThat(result.currentStepCount()).isEqualTo(34_000);
        assertThat(result.stepCountFetchFromAt()).isEqualTo(fetchFromAt);
        assertThat(result.challengeStatus()).isEqualTo(GroupChallengeStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("진행 중인 걸음수 챌린지가 없으면 가장 최근 완료한 챌린지 현황을 반환한다.")
    void getCurrentStepChallengeFallsBackToLatestCompletedChallenge() {
        StepChallengeService service = service();
        GroupChallenge groupChallenge = new GroupChallenge(100L, 10L, 1L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        groupChallenge.complete(LocalDateTime.of(2026, 8, 13, 20, 0));
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.empty());
        given(groupChallengeRepository
            .findFirstByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNullOrderByCompletedAtDescIdDesc(
                10L,
                List.of(1L),
                GroupChallengeStatus.COMPLETED
            ))
            .willReturn(Optional.of(groupChallenge));
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(1L, ChallengeType.STEP))
            .willReturn(Optional.of(challenge(1L, "서울-인천")));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(1L))
            .willReturn(Optional.of(stepDetail(1L, "인천", 150_000)));
        given(stepRecordRepository.sumStepCountByGroupChallengeId(100L)).willReturn(187_267L);

        StepChallengeStatusResult result = service.getCurrentStepChallenge(1L, 10L);

        assertThat(result.groupChallengeId()).isEqualTo(100L);
        assertThat(result.currentStepCount()).isEqualTo(187_267);
        assertThat(result.challengeStatus()).isEqualTo(GroupChallengeStatus.COMPLETED);
    }

    @Test
    @DisplayName("그룹 기본 걸음수 챌린지는 displayOrder가 가장 낮은 마스터로 한 번만 생성한다.")
    void initializeDefaultStepChallenge() {
        StepChallengeService service = service();
        given(idGenerator.nextId()).willReturn(100L);
        givenStepChallenges(List.of(challenge(1L, "서울-인천"), challenge(2L, "서울-천안")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L, 2L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.empty());
        given(stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(List.of(1L, 2L)))
            .willReturn(List.of(stepDetail(2L, "천안", 200_000), stepDetail(1L, "인천", 150_000)));

        service.initializeDefaultStepChallenge(10L);

        then(groupChallengeRepository).should().save(groupChallengeCaptor.capture());
        assertThat(groupChallengeCaptor.getValue().getGroupId()).isEqualTo(10L);
        assertThat(groupChallengeCaptor.getValue().getChallengeId()).isEqualTo(1L);
        assertThat(groupChallengeCaptor.getValue().getGroupChallengeStatus()).isEqualTo(GroupChallengeStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("목표에 도달하면 챌린지를 완료하고 다음 챌린지를 시작한 뒤 완료 알림을 요청한다.")
    void upsertDailyStepRecordCompletesAndStartsNextChallenge() {
        StepChallengeService service = service();
        LocalDate today = LocalDate.now();
        GroupChallenge groupChallenge = givenStepRecordReachingTarget(
            today,
            List.of(challenge(1L, "서울-인천"), challenge(2L, "서울-천안"), challenge(3L, "서울-대전"))
        );
        given(stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(List.of(1L, 2L, 3L)))
            .willReturn(List.of(
                stepDetail(3L, "대전", 300_000),
                stepDetail(1L, "인천", 15_000),
                stepDetail(2L, "천안", 200_000)
            ));
        given(idGenerator.nextId()).willReturn(200L, 300L);

        StepRecordUpsertResult result = service.upsertDailyStepRecord(
            1L,
            10L,
            new StepRecordUpsertCommand(today, 8_200)
        );

        then(stepRecordRepository).should().upsertDailyStepCount(
            eq(200L), eq(100L), eq(1L), eq(today), eq(8_200), eq("API"), any(LocalDateTime.class));
        assertThat(groupChallenge.getGroupChallengeStatus()).isEqualTo(GroupChallengeStatus.COMPLETED);
        assertThat(result).isEqualTo(new StepRecordUpsertResult(100L, today, 8_200, 15_000, 15_000, true));
        then(groupChallengeRepository).should().save(groupChallengeCaptor.capture());
        assertThat(groupChallengeCaptor.getValue().getId()).isEqualTo(300L);
        assertThat(groupChallengeCaptor.getValue().getChallengeId()).isEqualTo(2L);
        assertThat(groupChallengeCaptor.getValue().getStartsOn()).isEqualTo(today);
        assertThat(groupChallengeCaptor.getValue().getGroupChallengeStatus())
            .isEqualTo(GroupChallengeStatus.IN_PROGRESS);
        then(notificationRequestService).should().requestStepChallengeCompleted(10L, 100L, "인천", "천안");
    }

    @Test
    @DisplayName("마지막 챌린지를 완료하면 새 챌린지를 만들지 않고 완료 알림만 요청한다.")
    void upsertDailyStepRecordCompletesLastChallenge() {
        StepChallengeService service = service();
        LocalDate today = LocalDate.now();
        GroupChallenge groupChallenge = givenStepRecordReachingTarget(today, List.of(challenge(1L, "서울-제주")));
        given(stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(List.of(1L)))
            .willReturn(List.of(stepDetail(1L, "인천", 15_000)));
        given(idGenerator.nextId()).willReturn(200L);

        service.upsertDailyStepRecord(1L, 10L, new StepRecordUpsertCommand(today, 8_200));

        assertThat(groupChallenge.getGroupChallengeStatus()).isEqualTo(GroupChallengeStatus.COMPLETED);
        then(groupChallengeRepository).should(never()).save(any());
        then(notificationRequestService).should().requestStepChallengeCompleted(10L, 100L, "인천", null);
    }

    @Test
    @DisplayName("같은 날짜의 누적 걸음 수를 다시 저장하면 기존 날짜 기록만 갱신한다.")
    void updateExistingDailyStepRecord() {
        StepChallengeService service = service();
        LocalDate today = LocalDate.now();
        GroupChallenge groupChallenge = new GroupChallenge(
            100L,
            10L,
            1L,
            today.minusDays(1),
            LocalDate.of(9999, 12, 31)
        );
        StepRecord existing = new StepRecord(200L, 100L, 1L, today, 8_200, StepSource.API);
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(groupChallenge));
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(1L, ChallengeType.STEP))
            .willReturn(Optional.of(challenge(1L, "서울-인천")));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(1L))
            .willReturn(Optional.of(stepDetail(1L, "인천", 15_000)));
        given(stepRecordRepository.findByGroupChallengeIdAndMemberIdAndRecordedOnAndDeletedAtIsNull(100L, 1L, today))
            .willReturn(Optional.of(existing));
        given(stepRecordRepository.sumStepCountByGroupChallengeId(100L)).willReturn(8_200L);

        StepRecordUpsertResult result = service.upsertDailyStepRecord(
            1L,
            10L,
            new StepRecordUpsertCommand(today, 8_200)
        );

        then(stepRecordRepository).should().upsertDailyStepCount(
            any(), eq(100L), eq(1L), eq(today), eq(8_200), eq("API"), any(LocalDateTime.class));
        then(stepRecordRepository).should(never()).save(any(StepRecord.class));
        assertThat(result).isEqualTo(new StepRecordUpsertResult(100L, today, 8_200, 8_200, 15_000, false));
    }

    @Test
    @DisplayName("같은 날짜에 더 작은 걸음 수가 다시 들어와도 기존 누적 걸음 수를 유지한다.")
    void keepExistingDailyStepRecordWhenLowerStepCountArrives() {
        StepChallengeService service = service();
        LocalDate today = LocalDate.now();
        GroupChallenge groupChallenge = new GroupChallenge(
            100L,
            10L,
            1L,
            today.minusDays(1),
            LocalDate.of(9999, 12, 31)
        );
        StepRecord existing = new StepRecord(200L, 100L, 1L, today, 4_000, StepSource.API);
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(groupChallenge));
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(1L, ChallengeType.STEP))
            .willReturn(Optional.of(challenge(1L, "서울-인천")));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(1L))
            .willReturn(Optional.of(stepDetail(1L, "인천", 15_000)));
        given(stepRecordRepository.findByGroupChallengeIdAndMemberIdAndRecordedOnAndDeletedAtIsNull(100L, 1L, today))
            .willReturn(Optional.of(existing));
        given(stepRecordRepository.sumStepCountByGroupChallengeId(100L)).willReturn(4_000L);

        StepRecordUpsertResult result = service.upsertDailyStepRecord(
            1L,
            10L,
            new StepRecordUpsertCommand(today, 0)
        );

        then(stepRecordRepository).should().upsertDailyStepCount(
            any(), eq(100L), eq(1L), eq(today), eq(0), eq("API"), any(LocalDateTime.class));
        then(stepRecordRepository).should(never()).save(any(StepRecord.class));
        assertThat(result).isEqualTo(new StepRecordUpsertResult(100L, today, 4_000, 4_000, 15_000, false));
    }

    @Test
    @DisplayName("완료한 걸음수 챌린지 목적지를 걸어간 지역으로 반환한다.")
    void getWalkedRegions() {
        StepChallengeService service = service();
        GroupChallenge incheon = new GroupChallenge(100L, 10L, 1L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        GroupChallenge cheonan = new GroupChallenge(101L, 10L, 2L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        incheon.complete(LocalDateTime.now());
        cheonan.complete(LocalDateTime.now());
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천"), challenge(2L, "서울-천안")));
        given(stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(List.of(1L, 2L)))
            .willReturn(List.of(
                stepDetail(1L, "인천", 150_000),
                stepDetail(2L, "천안", 200_000)
            ));
        given(groupChallengeRepository
            .findByGroupIdAndChallengeIdInAndGroupChallengeStatusInAndDeletedAtIsNullOrderByEndedAtAscIdAsc(
                10L,
                List.of(1L, 2L),
                List.of(GroupChallengeStatus.COMPLETED)
            ))
            .willReturn(List.of(incheon, cheonan));

        WalkedRegionListResult result = service.getWalkedRegions(1L, 10L);

        assertThat(result.regions())
            .extracting("regionName", "regionImageUrl")
            .containsExactly(
                org.assertj.core.groups.Tuple.tuple("인천", "regions/인천.png"),
                org.assertj.core.groups.Tuple.tuple("천안", "regions/천안.png")
            );
    }

    @Test
    @DisplayName("변경 가능한 걸음수 챌린지 목록은 노출 순서와 현재 선택 및 달성 여부를 반환한다.")
    void getStepChallengeOptions() {
        StepChallengeService service = service();
        GroupChallenge current = new GroupChallenge(100L, 10L, 2L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        GroupChallenge completed = new GroupChallenge(101L, 10L, 1L, LocalDate.now().minusDays(2), LocalDate.now());
        completed.complete(LocalDateTime.now());
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천"), challenge(2L, "서울-천안")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L, 2L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(current));
        given(groupChallengeRepository.findAllByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L, 2L),
            GroupChallengeStatus.COMPLETED
        )).willReturn(List.of(completed));
        given(stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(List.of(1L, 2L)))
            .willReturn(List.of(
                stepDetail(2L, "천안", 200_000),
                stepDetail(1L, "인천", 150_000)
            ));

        StepChallengeService.StepChallengeOptionListResult result = service.getStepChallengeOptions(1L, 10L);

        assertThat(result.options())
            .extracting("challengeId", "title", "destination", "targetStepCount", "selected", "completed")
            .containsExactly(
                org.assertj.core.groups.Tuple.tuple(1L, "서울-인천", "인천", 150_000, false, true),
                org.assertj.core.groups.Tuple.tuple(2L, "서울-천안", "천안", 200_000, true, false)
            );
    }

    @Test
    @DisplayName("기여도 순위는 걸음수 내림차순, 가입일 오름차순으로 반환한다.")
    void getStepRankings() {
        StepChallengeService service = service();
        GroupChallenge groupChallenge = new GroupChallenge(100L, 10L, 1L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(groupChallenge));
        given(stepRecordRepository.sumStepCountByMember(100L))
            .willReturn(List.of(new Object[]{3L, 20_000L}, new Object[]{1L, 10_000L}));
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(
            groupMember(1L, "민석", LocalDateTime.of(2026, 1, 1, 10, 0)),
            groupMember(2L, "예은", LocalDateTime.of(2026, 1, 2, 10, 0)),
            groupMember(3L, "도윤", LocalDateTime.of(2026, 1, 3, 10, 0))
        ));

        StepRankingListResult result = service.getStepRankings(1L, 10L);

        assertThat(result.rankings())
            .extracting("rank", "memberId", "nickname", "profileImageUrl", "stepCount")
            .containsExactly(
                org.assertj.core.groups.Tuple.tuple(
                    1,
                    3L,
                    "도윤",
                    "https://storage.example.com/profiles/member-3.jpg",
                    20_000
                ),
                org.assertj.core.groups.Tuple.tuple(
                    2,
                    1L,
                    "민석",
                    "https://storage.example.com/profiles/member-1.jpg",
                    10_000
                ),
                org.assertj.core.groups.Tuple.tuple(
                    3,
                    2L,
                    "예은",
                    "https://storage.example.com/profiles/member-2.jpg",
                    0
                )
            );
    }

    @Test
    @DisplayName("진행 중인 걸음수 챌린지가 없으면 가장 최근 완료한 챌린지의 최종 기여도 순위를 반환한다.")
    void getStepRankingsForLatestCompletedChallenge() {
        StepChallengeService service = service();
        GroupChallenge groupChallenge = new GroupChallenge(100L, 10L, 1L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        groupChallenge.complete(LocalDateTime.of(2026, 8, 13, 20, 0));
        givenValidGroupMembership();
        givenStepChallenges(List.of(challenge(1L, "서울-인천")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.empty());
        given(groupChallengeRepository
            .findFirstByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNullOrderByCompletedAtDescIdDesc(
                10L,
                List.of(1L),
                GroupChallengeStatus.COMPLETED
            ))
            .willReturn(Optional.of(groupChallenge));
        given(stepRecordRepository.sumStepCountByMember(100L))
            .willReturn(List.<Object[]>of(new Object[]{1L, 150_000L}));
        given(groupMemberRepository.findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(List.of(groupMember(1L, "민석", LocalDateTime.of(2026, 1, 1, 10, 0))));

        StepRankingListResult result = service.getStepRankings(1L, 10L);

        assertThat(result.rankings()).singleElement()
            .extracting("rank", "memberId", "stepCount")
            .containsExactly(1, 1L, 150_000);
    }

    @Test
    @DisplayName("챌린지를 변경하면 기존 진행 챌린지를 초기화하고 새 그룹 챌린지를 만든다.")
    void changeStepChallenge() {
        StepChallengeService service = service();
        GroupChallenge current = new GroupChallenge(100L, 10L, 1L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        LocalDateTime fetchFromAt = LocalDateTime.of(2026, 8, 6, 14, 40);
        givenValidGroupMembership();
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(2L, ChallengeType.STEP))
            .willReturn(Optional.of(challenge(2L, "서울-천안")));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(2L))
            .willReturn(Optional.of(stepDetail(2L, "천안", 200_000)));
        givenStepChallenges(List.of(challenge(1L, "서울-인천"), challenge(2L, "서울-천안")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L, 2L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(current));
        given(idGenerator.nextId()).willReturn(200L);
        given(groupChallengeRepository.save(any(GroupChallenge.class)))
            .willAnswer(invocation -> {
                GroupChallenge groupChallenge = invocation.getArgument(0);
                setCreatedAt(groupChallenge, fetchFromAt);
                return groupChallenge;
            });

        StepChallengeChangeResult result = service.changeStepChallenge(1L, 10L, new StepChallengeChangeCommand(2L));

        assertThat(current.getGroupChallengeStatus()).isEqualTo(GroupChallengeStatus.RESET);
        assertThat(current.getEndedAt()).isNotNull();
        then(groupChallengeRepository).should().save(groupChallengeCaptor.capture());
        assertThat(groupChallengeCaptor.getValue().getId()).isEqualTo(200L);
        assertThat(groupChallengeCaptor.getValue().getGroupId()).isEqualTo(10L);
        assertThat(groupChallengeCaptor.getValue().getChallengeId()).isEqualTo(2L);
        assertThat(result).isEqualTo(new StepChallengeChangeResult(200L, 2L, "서울-천안", 200_000, 0, fetchFromAt));
    }

    @Test
    @DisplayName("같은 챌린지로 변경 요청하면 진행률을 초기화하지 않고 현재 상태를 반환한다.")
    void changeSameStepChallenge() {
        StepChallengeService service = service();
        GroupChallenge current = new GroupChallenge(100L, 10L, 2L, LocalDate.now(), LocalDate.of(9999, 12, 31));
        LocalDateTime fetchFromAt = LocalDateTime.of(2026, 8, 6, 14, 40);
        setCreatedAt(current, fetchFromAt);
        givenValidGroupMembership();
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(2L, ChallengeType.STEP))
            .willReturn(Optional.of(challenge(2L, "서울-천안")));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(2L))
            .willReturn(Optional.of(stepDetail(2L, "천안", 200_000)));
        givenStepChallenges(List.of(challenge(1L, "서울-인천"), challenge(2L, "서울-천안")));
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            List.of(1L, 2L),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(current));
        given(stepRecordRepository.sumStepCountByGroupChallengeId(100L)).willReturn(12_345L);

        StepChallengeChangeResult result = service.changeStepChallenge(1L, 10L, new StepChallengeChangeCommand(2L));

        assertThat(current.getGroupChallengeStatus()).isEqualTo(GroupChallengeStatus.IN_PROGRESS);
        assertThat(current.getEndedAt()).isNull();
        then(groupChallengeRepository).should(org.mockito.Mockito.never()).save(any(GroupChallenge.class));
        assertThat(result).isEqualTo(new StepChallengeChangeResult(100L, 2L, "서울-천안", 200_000, 12_345, fetchFromAt));
    }

    @Test
    @DisplayName("그룹에 참여하지 않은 회원은 걸음수 챌린지를 조회할 수 없다.")
    void throwGroupMemberNotFound() {
        StepChallengeService service = service();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(new ModyGroup(10L, "ABCD2345", "모디")));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(false);

        assertThatThrownBy(() -> service.getCurrentStepChallenge(1L, 10L))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(ErrorStatus.GROUP_MEMBER_NOT_FOUND));
    }

    private GroupChallenge givenStepRecordReachingTarget(LocalDate today, List<Challenge> challenges) {
        GroupChallenge groupChallenge = new GroupChallenge(
            100L,
            10L,
            1L,
            today.minusDays(1),
            LocalDate.of(9999, 12, 31)
        );
        givenValidGroupMembership();
        givenStepChallenges(challenges);
        given(groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            10L,
            challenges.stream().map(Challenge::getId).toList(),
            GroupChallengeStatus.IN_PROGRESS
        )).willReturn(Optional.of(groupChallenge));
        given(challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(1L, ChallengeType.STEP))
            .willReturn(Optional.of(challenges.get(0)));
        given(stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(1L))
            .willReturn(Optional.of(stepDetail(1L, "인천", 15_000)));
        given(stepRecordRepository.findByGroupChallengeIdAndMemberIdAndRecordedOnAndDeletedAtIsNull(100L, 1L, today))
            .willReturn(Optional.of(new StepRecord(200L, 100L, 1L, today, 8_200, StepSource.API)));
        given(stepRecordRepository.sumStepCountByGroupChallengeId(100L)).willReturn(15_000L);
        return groupChallenge;
    }

    private StepChallengeService service() {
        return new StepChallengeService(
            idGenerator,
            memberRepository,
            modyGroupRepository,
            groupMemberRepository,
            challengeRepository,
            stepChallengeDetailRepository,
            groupChallengeRepository,
            stepRecordRepository,
            new ImageUrlResolver(new UploadProperties()),
            notificationRequestService
        );
    }

    private void givenValidGroupMembership() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member()));
        given(modyGroupRepository.findById(10L)).willReturn(Optional.of(new ModyGroup(10L, "ABCD2345", "모디")));
        given(groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            1L,
            10L,
            GroupMemberStatus.JOINED
        )).willReturn(true);
    }

    private void givenStepChallenges(List<Challenge> challenges) {
        given(challengeRepository.findByChallengeTypeAndDeletedAtIsNull(ChallengeType.STEP)).willReturn(challenges);
    }

    private Member member() {
        return new Member(1L, "민석", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(68.0));
    }

    private Challenge challenge(Long id, String title) {
        return new Challenge(id, ChallengeType.STEP, title, title + " 챌린지");
    }

    private StepChallengeDetail stepDetail(Long challengeId, String destination, int targetStepCount) {
        return new StepChallengeDetail(
            challengeId + 1000,
            challengeId,
            "서울",
            destination,
            BigDecimal.valueOf(60.0),
            targetStepCount,
            challengeId.intValue()
        );
    }

    private GroupMember groupMember(Long memberId, String nickname, LocalDateTime joinedAt) {
        return new GroupMember(
            memberId + 100,
            memberId,
            10L,
            nickname,
            "profiles/member-" + memberId + ".jpg",
            joinedAt
        );
    }

    private void setCreatedAt(GroupChallenge groupChallenge, LocalDateTime createdAt) {
        ReflectionTestUtils.setField(groupChallenge, "createdAt", createdAt);
    }
}
